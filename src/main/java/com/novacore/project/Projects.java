package com.novacore.project;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Point d'entrée « projets » pour les autres modules : participations d'un membre aux projets
 * CODEV, sans accès aux entités internes.
 */
public interface Projects {

	/**
	 * Projets dont {@code userId} est membre et que {@code viewerId} (null = anonyme) a le droit de voir.
	 * Les brouillons ne sont visibles que des membres du projet. Du plus récent au plus ancien.
	 */
	List<ProjectContribution> contributionsOf(UUID userId, UUID viewerId);

	boolean isMember(UUID projectId, UUID userId);

	/** Fiche courte d'un projet si {@code viewerId} (null = anonyme) a le droit de le voir. */
	Optional<ProjectCard> visibleCard(UUID projectId, UUID viewerId);

}
