package com.novacore.identity.application;

import java.time.Clock;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.domain.AccountStatus;
import com.novacore.identity.domain.Role;
import com.novacore.identity.domain.UserAccount;
import com.novacore.identity.domain.UserAccountRepository;
import com.novacore.identity.domain.UserSessionRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Administration des comptes : recherche et rôles globaux. Les rôles contextuels (responsable d'un
 * projet, d'une communauté, d'une organisation) sont gérés dans leurs modules.
 */
@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserService {

	/** Rôles attribuables ; MEMBER est implicite et toujours conservé. */
	private static final Set<Role> ASSIGNABLE = EnumSet.of(Role.MODERATOR, Role.ADMIN);

	private final UserAccountRepository users;

	private final UserSessionRepository sessions;

	private final AuditLogger audit;

	private final Clock clock;

	AdminUserService(UserAccountRepository users, UserSessionRepository sessions, AuditLogger audit, Clock clock) {
		this.users = users;
		this.sessions = sessions;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Page<UserAccount> search(String status, String role, String search, Pageable pageable) {
		AccountStatus parsedStatus = StringUtils.hasText(status) ? parse(AccountStatus.class, status, "INVALID_STATUS")
				: null;
		Role parsedRole = StringUtils.hasText(role) ? parse(Role.class, role, "INVALID_ROLE") : null;
		String term = StringUtils.hasText(search) ? search.strip() : "";
		return users.search(parsedStatus, parsedRole, term, pageable);
	}

	@Transactional(readOnly = true)
	public UserAccount get(UUID userId) {
		return load(userId);
	}

	/**
	 * Remplace les rôles globaux. Un retrait de rôle ferme les sessions du compte pour prendre effet tout de
	 * suite ; un ajout s'applique au prochain renouvellement du jeton.
	 */
	public UserAccount replaceRoles(UUID userId, UUID actorId, Collection<String> requested, ClientInfo client) {
		UserAccount user = load(userId);
		if (user.getStatus() == AccountStatus.DELETED) {
			throw ApiException.conflict("ACCOUNT_DELETED", "Ce compte a été supprimé.");
		}
		Set<Role> roles = EnumSet.noneOf(Role.class);
		for (String value : requested == null ? Set.<String>of() : requested) {
			Role role = parse(Role.class, value, "INVALID_ROLE");
			if (role != Role.MEMBER) {
				if (!ASSIGNABLE.contains(role)) {
					throw ApiException.badRequest("INVALID_ROLE", "Rôle non attribuable : " + value);
				}
				roles.add(role);
			}
		}
		boolean losesAdmin = user.getRoles().contains(Role.ADMIN) && !roles.contains(Role.ADMIN);
		if (losesAdmin && user.getId().equals(actorId)) {
			throw ApiException.conflict("CANNOT_REMOVE_OWN_ADMIN",
					"Vous ne pouvez pas retirer votre propre rôle d'administrateur.");
		}
		if (losesAdmin && user.getStatus() == AccountStatus.ACTIVE && users.countActiveAdmins() <= 1) {
			throw ApiException.conflict("LAST_ADMIN", "La plateforme doit garder au moins un administrateur actif.");
		}
		Set<Role> before = EnumSet.copyOf(user.getRoles());
		user.replaceRoles(roles);
		boolean removed = before.stream().anyMatch(r -> !user.getRoles().contains(r));
		if (removed) {
			sessions.revokeAll(user.getId(), clock.instant());
		}
		if (!before.equals(user.getRoles())) {
			audit.record(actorId, "USER_ROLES_CHANGED", "USER", user.getId(), client,
					names(before) + " -> " + names(user.getRoles()));
		}
		return user;
	}

	private UserAccount load(UUID userId) {
		return users.findById(userId)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable."));
	}

	private static String names(Set<Role> roles) {
		return roles.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String value, String code) {
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw ApiException.badRequest(code, "Valeur invalide : " + value);
		}
	}

}
