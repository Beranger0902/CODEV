package com.novacore.project;

import java.util.Set;
import java.util.UUID;

/** Fiche courte d'un projet, pour le présenter ailleurs (publication du fil, par exemple). */
public record ProjectCard(UUID id, String name, String status, String summary, Set<UUID> technologyIds,
		boolean recruiting) {
}
