package com.novacore.identity.application;

import java.time.Clock;
import java.util.UUID;

import com.novacore.identity.domain.UserSessionRepository;
import com.novacore.shared.security.CurrentUser;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Refuse un jeton d'accès dont la session a été fermée (déconnexion, changement de mot de passe,
 * retrait de rôle) ou dont le compte n'est plus actif (suspendu, désactivé, supprimé). Sans ce contrôle,
 * le jeton resterait valable jusqu'à son expiration (15 min). Coût : une requête indexée par appel.
 */
@Component
class ActiveSessionValidator implements OAuth2TokenValidator<Jwt> {

	private static final OAuth2Error SESSION_CLOSED = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN,
			"La session de ce jeton est fermée.", null);

	private final UserSessionRepository sessions;

	private final Clock clock;

	ActiveSessionValidator(UserSessionRepository sessions, Clock clock) {
		this.sessions = sessions;
		this.clock = clock;
	}

	@Override
	public OAuth2TokenValidatorResult validate(Jwt jwt) {
		String sessionId = jwt.getClaimAsString(CurrentUser.SESSION_CLAIM);
		if (sessionId == null) {
			return OAuth2TokenValidatorResult.failure(SESSION_CLOSED);
		}
		try {
			return sessions.isUsable(UUID.fromString(sessionId), clock.instant()) ? OAuth2TokenValidatorResult.success()
					: OAuth2TokenValidatorResult.failure(SESSION_CLOSED);
		}
		catch (IllegalArgumentException ex) {
			return OAuth2TokenValidatorResult.failure(SESSION_CLOSED);
		}
	}

}
