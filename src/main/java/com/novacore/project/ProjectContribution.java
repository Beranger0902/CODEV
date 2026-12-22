package com.novacore.project;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Participation vérifiable d'un membre à un projet CODEV, exposée aux autres modules (profil).
 *
 * @param role rôle dans le projet (OWNER, MAINTAINER, CONTRIBUTOR)
 * @param completedTasks tâches terminées qui lui étaient assignées
 */
public record ProjectContribution(UUID projectId, String name, String status, String role, Instant joinedAt,
		Set<UUID> technologyIds, long completedTasks) {
}
