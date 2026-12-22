package com.novacore.identity;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Situation d'un compte vue par la modération : statut, suspension éventuelle et rôles globaux.
 * N'expose pas l'adresse e-mail.
 */
public record AccountStanding(UUID userId, String username, String displayName, String status,
		Instant suspendedUntil, String suspensionReason, Set<String> roles) {
}
