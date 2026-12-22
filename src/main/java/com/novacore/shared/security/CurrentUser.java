package com.novacore.shared.security;

import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lecture des informations de l'utilisateur connecté depuis son jeton d'accès.
 */
public final class CurrentUser {

	public static final String SESSION_CLAIM = "sid";

	public static final String ROLES_CLAIM = "roles";

	private CurrentUser() {
	}

	public static UUID id(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}

	public static UUID sessionId(Jwt jwt) {
		return UUID.fromString(jwt.getClaimAsString(SESSION_CLAIM));
	}

	/** Vrai pour un modérateur ou un administrateur (rôles globaux du claim {@code roles}). */
	public static boolean isModerator(Jwt jwt) {
		List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
		return roles != null && (roles.contains("MODERATOR") || roles.contains("ADMIN"));
	}

	public static boolean isAdmin(Jwt jwt) {
		List<String> roles = jwt.getClaimAsStringList(ROLES_CLAIM);
		return roles != null && roles.contains("ADMIN");
	}

}
