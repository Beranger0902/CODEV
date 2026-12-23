package com.novacore.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.identity.AccountDeleted;
import com.novacore.identity.domain.AccountStatus;
import com.novacore.identity.domain.OneTimeToken;
import com.novacore.identity.domain.OneTimeTokenRepository;
import com.novacore.identity.domain.Role;
import com.novacore.identity.domain.TokenPurpose;
import com.novacore.identity.domain.UserAccount;
import com.novacore.identity.domain.UserAccountRepository;
import com.novacore.identity.domain.UserSessionRepository;
import com.novacore.notification.Notifier;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cycle de vie du compte par son titulaire : modification, désactivation et suppression.
 * <p>
 * Procédure de suppression : la demande (mot de passe + confirmation) désactive le compte tout de suite ;
 * l'anonymisation a lieu au terme du délai de grâce, sauf si le titulaire se reconnecte avant. Les
 * contributions publiques (questions, réponses) restent, sans identité ; les modules effacent les données
 * personnelles en écoutant {@link AccountDeleted}.
 */
@Service
@Transactional
public class AccountLifecycleService {

	static final String DELETION_CONFIRMATION = "SUPPRIMER";

	private static final Logger log = LoggerFactory.getLogger(AccountLifecycleService.class);

	private final UserAccountRepository users;

	private final UserSessionRepository sessions;

	private final OneTimeTokenRepository tokens;

	private final PasswordEncoder passwordEncoder;

	private final IdentityMails mails;

	private final AuditLogger audit;

	private final IdentityProperties properties;

	private final ApplicationEventPublisher events;

	private final Notifier notifier;

	private final Clock clock;

	AccountLifecycleService(UserAccountRepository users, UserSessionRepository sessions, OneTimeTokenRepository tokens,
			PasswordEncoder passwordEncoder, IdentityMails mails, AuditLogger audit, IdentityProperties properties,
			ApplicationEventPublisher events, Notifier notifier, Clock clock) {
		this.users = users;
		this.sessions = sessions;
		this.tokens = tokens;
		this.passwordEncoder = passwordEncoder;
		this.mails = mails;
		this.audit = audit;
		this.properties = properties;
		this.events = events;
		this.notifier = notifier;
		this.clock = clock;
	}

	// --- modification ---

	public UserAccount rename(UUID userId, String displayName, ClientInfo client) {
		UserAccount user = load(userId);
		String clean = displayName == null ? "" : displayName.strip();
		if (clean.isEmpty()) {
			throw ApiException.badRequest("INVALID_DISPLAY_NAME", "Le nom d'affichage est obligatoire.");
		}
		user.rename(clean);
		audit.record(userId, "DISPLAY_NAME_CHANGED", "USER", userId, client);
		return user;
	}

	/** Le nom d'utilisateur sert d'adresse au profil public : un changement tous les 30 jours au plus. */
	public UserAccount changeUsername(UUID userId, String username, ClientInfo client) {
		UserAccount user = load(userId);
		String normalized = Credentials.normalizeUsername(username);
		if (normalized.equals(user.getUsername())) {
			return user;
		}
		Instant now = clock.instant();
		Instant nextChange = user.getUsernameChangedAt() == null ? null
				: user.getUsernameChangedAt().plus(properties.usernameChangeCooldown());
		if (nextChange != null && nextChange.isAfter(now)) {
			throw ApiException.conflict("USERNAME_CHANGE_TOO_SOON",
					"Vous pourrez de nouveau changer de nom d'utilisateur le " + IdentityMails.formatDate(nextChange) + ".");
		}
		if (Credentials.isReservedUsername(normalized) || users.existsByUsername(normalized)) {
			throw ApiException.conflict("USERNAME_UNAVAILABLE", "Ce nom d'utilisateur n'est pas disponible.");
		}
		String previous = user.getUsername();
		user.changeUsername(normalized, now);
		audit.record(userId, "USERNAME_CHANGED", "USER", userId, client, previous + " -> " + normalized);
		return user;
	}

	/**
	 * Le lien de confirmation part sur la nouvelle adresse. Si elle appartient déjà à un compte, la réponse
	 * est identique et seul son titulaire est prévenu : on ne révèle pas quelles adresses sont inscrites.
	 */
	public void requestEmailChange(UUID userId, String newEmail, String currentPassword, ClientInfo client) {
		UserAccount user = load(userId);
		requirePassword(user, currentPassword);
		String normalized = Credentials.normalizeEmail(newEmail);
		if (normalized.equals(user.getEmail())) {
			throw ApiException.badRequest("SAME_EMAIL", "C'est déjà l'adresse de votre compte.");
		}
		var owner = users.findByEmail(normalized);
		if (owner.isPresent()) {
			mails.emailChangeConflict(owner.get());
			return;
		}
		Instant now = clock.instant();
		user.requestEmailChange(normalized);
		tokens.invalidateAll(userId, TokenPurpose.EMAIL_CHANGE, now);
		String token = SecureTokens.generate();
		tokens.save(OneTimeToken.issue(userId, TokenPurpose.EMAIL_CHANGE, SecureTokens.hash(token), now,
				properties.verificationTokenTtl()));
		mails.emailChangeConfirmation(user, normalized, token);
		audit.record(userId, "EMAIL_CHANGE_REQUESTED", "USER", userId, client);
	}

	/** Lien reçu sur la nouvelle adresse ; l'ancienne est prévenue du changement. */
	public void confirmEmailChange(String token, ClientInfo client) {
		Instant now = clock.instant();
		OneTimeToken stored = tokens.findByTokenHashAndPurpose(SecureTokens.hash(token), TokenPurpose.EMAIL_CHANGE)
			.filter(t -> t.isUsable(now))
			.orElseThrow(() -> ApiException.badRequest("INVALID_TOKEN", "Ce lien de confirmation est invalide ou a expiré."));
		UserAccount user = load(stored.getUserId());
		if (user.getPendingEmail() == null || user.getStatus() != AccountStatus.ACTIVE) {
			throw ApiException.badRequest("INVALID_TOKEN", "Ce lien de confirmation est invalide ou a expiré.");
		}
		if (users.existsByEmail(user.getPendingEmail())) {
			// Adresse prise entre la demande et la confirmation.
			throw ApiException.conflict("EMAIL_UNAVAILABLE", "Cette adresse est déjà utilisée par un autre compte.");
		}
		stored.consume(now);
		String previous = user.getEmail();
		user.confirmEmailChange(now);
		mails.emailChanged(user, previous);
		audit.record(user.getId(), "EMAIL_CHANGED", "USER", user.getId(), client);
	}

	// --- désactivation et suppression ---

	/** Désactivation réversible : se reconnecter réactive le compte. */
	public void deactivate(UUID userId, String currentPassword, ClientInfo client) {
		UserAccount user = load(userId);
		requirePassword(user, currentPassword);
		requireNotLastAdmin(user);
		user.deactivate(clock.instant());
		sessions.revokeAll(userId, clock.instant());
		mails.accountDeactivated(user);
		audit.record(userId, "ACCOUNT_DEACTIVATED", "USER", userId, client);
	}

	public Instant requestDeletion(UUID userId, String currentPassword, String confirmation, ClientInfo client) {
		if (!DELETION_CONFIRMATION.equals(confirmation == null ? null : confirmation.strip())) {
			throw ApiException.badRequest("CONFIRMATION_REQUIRED",
					"Tapez « " + DELETION_CONFIRMATION + " » pour confirmer la suppression.");
		}
		UserAccount user = load(userId);
		requirePassword(user, currentPassword);
		requireNotLastAdmin(user);
		Instant now = clock.instant();
		Instant deleteAt = now.plus(properties.deletionGracePeriod());
		user.scheduleDeletion(now, deleteAt);
		sessions.revokeAll(userId, now);
		mails.deletionScheduled(user);
		audit.record(userId, "ACCOUNT_DELETION_REQUESTED", "USER", userId, client, "le " + deleteAt);
		return deleteAt;
	}

	/** Anonymise les comptes arrivés à échéance ; appelé périodiquement. Renvoie le nombre traité. */
	public int purgeDueDeletions() {
		Instant now = clock.instant();
		List<UserAccount> due = users.findDueDeletions(now);
		for (UserAccount user : due) {
			mails.accountDeleted(user);
			UUID id = user.getId();
			String marker = id.toString().replace("-", "").substring(0, 12);
			// Valeurs impossibles à obtenir à l'inscription (le nom d'utilisateur ne peut pas commencer par « _ »).
			user.anonymize("deleted+" + id + "@deleted.invalid", "_deleted_" + marker,
					passwordEncoder.encode(SecureTokens.generate()));
			sessions.deleteAllOf(id);
			tokens.deleteAllOf(id);
			notifier.forget(id);
			audit.record(null, "ACCOUNT_DELETED", "USER", id, ClientInfo.unknown());
			events.publishEvent(new AccountDeleted(id));
		}
		if (!due.isEmpty()) {
			log.info("{} compte(s) supprimé(s) au terme du délai de grâce", due.size());
		}
		return due.size();
	}

	private void requirePassword(UserAccount user, String password) {
		if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
			throw ApiException.forbidden("INVALID_PASSWORD", "Mot de passe incorrect.");
		}
	}

	/** La plateforme garde toujours au moins un administrateur actif. */
	private void requireNotLastAdmin(UserAccount user) {
		if (user.getRoles().contains(Role.ADMIN) && users.countActiveAdmins() <= 1) {
			throw ApiException.conflict("LAST_ADMIN",
					"Vous êtes le dernier administrateur : nommez-en un autre avant de partir.");
		}
	}

	private UserAccount load(UUID userId) {
		return users.findById(userId)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable."));
	}

}
