package com.novacore.identity.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.AccountModeration;
import com.novacore.identity.AccountStanding;
import com.novacore.identity.domain.AccountStatus;
import com.novacore.identity.domain.Role;
import com.novacore.identity.domain.UserAccount;
import com.novacore.identity.domain.UserAccountRepository;
import com.novacore.identity.domain.UserSessionRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class AccountModerationService implements AccountModeration {

	private final UserAccountRepository users;

	private final UserSessionRepository sessions;

	private final IdentityMails mails;

	private final AuditLogger audit;

	private final Clock clock;

	AccountModerationService(UserAccountRepository users, UserSessionRepository sessions, IdentityMails mails,
			AuditLogger audit, Clock clock) {
		this.users = users;
		this.sessions = sessions;
		this.mails = mails;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<AccountStanding> standing(UUID userId) {
		return users.findById(userId).map(AccountModerationService::toStanding);
	}

	@Override
	public AccountStanding suspend(UUID userId, UUID actorId, boolean actorIsAdmin, Instant until, String reason,
			ClientInfo client) {
		UserAccount user = load(userId);
		if (user.getId().equals(actorId)) {
			throw ApiException.forbidden("CANNOT_SANCTION_SELF", "Vous ne pouvez pas vous sanctionner vous-même.");
		}
		if (user.getRoles().contains(Role.ADMIN)) {
			throw ApiException.forbidden("CANNOT_SUSPEND_ADMIN", "Un administrateur ne peut pas être suspendu.");
		}
		if (user.getRoles().contains(Role.MODERATOR) && !actorIsAdmin) {
			throw ApiException.forbidden("CANNOT_SUSPEND_MODERATOR",
					"Seul un administrateur peut suspendre un modérateur.");
		}
		if (user.getStatus() != AccountStatus.ACTIVE && user.getStatus() != AccountStatus.SUSPENDED) {
			throw ApiException.conflict("ACCOUNT_NOT_ACTIVE", "Seul un compte actif peut être suspendu.");
		}
		Instant now = clock.instant();
		if (until != null && !until.isAfter(now)) {
			throw ApiException.badRequest("INVALID_SUSPENSION", "La fin de la suspension doit être dans le futur.");
		}
		user.suspend(until, reason);
		sessions.revokeAll(user.getId(), now);
		audit.record(actorId, "USER_SUSPENDED", "USER", user.getId(), client,
				(until != null ? "jusqu'au " + until : "sans échéance") + " : " + reason);
		mails.accountSuspended(user);
		return toStanding(user);
	}

	@Override
	public AccountStanding reinstate(UUID userId, UUID actorId, ClientInfo client) {
		UserAccount user = load(userId);
		if (user.getStatus() != AccountStatus.SUSPENDED) {
			throw ApiException.conflict("ACCOUNT_NOT_SUSPENDED", "Ce compte n'est pas suspendu.");
		}
		user.reinstate();
		audit.record(actorId, "USER_REINSTATED", "USER", user.getId(), client);
		mails.accountReinstated(user);
		return toStanding(user);
	}

	@Override
	public void warn(UUID userId, UUID actorId, String message, ClientInfo client) {
		UserAccount user = load(userId);
		if (user.getId().equals(actorId)) {
			throw ApiException.forbidden("CANNOT_SANCTION_SELF", "Vous ne pouvez pas vous sanctionner vous-même.");
		}
		audit.record(actorId, "USER_WARNED", "USER", user.getId(), client, message);
		mails.moderationWarning(user, message);
	}

	private UserAccount load(UUID userId) {
		return users.findById(userId)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable."));
	}

	private static AccountStanding toStanding(UserAccount user) {
		return new AccountStanding(user.getId(), user.getUsername(), user.getDisplayName(), user.getStatus().name(),
				user.getSuspendedUntil(), user.getSuspensionReason(),
				user.getRoles().stream().map(Enum::name).collect(Collectors.toSet()));
	}

}
