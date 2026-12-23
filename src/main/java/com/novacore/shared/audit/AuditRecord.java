package com.novacore.shared.audit;

import java.time.Instant;
import java.util.UUID;

/** Entrée du journal d'audit, en lecture. */
public record AuditRecord(UUID id, Instant occurredAt, UUID actorId, String action, String targetType, UUID targetId,
		String ipAddress, String details) {
}
