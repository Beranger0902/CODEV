package com.novacore.moderation;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Modération déléguée aux responsables d'un espace (une communauté) : ils voient les signalements de leur
 * périmètre et peuvent retirer le contenu ou classer le dossier. Le module appelant vérifie que l'acteur
 * est responsable de l'espace ; les sanctions de comptes restent réservées à l'équipe de modération.
 */
public interface ModerationDesk {

	Page<DeskCase> openCases(UUID scopeId, Pageable pageable);

	Optional<DeskCase> openCase(UUID caseId);

	void resolve(UUID caseId, UUID actorId, boolean removeContent, String note, ClientInfo client);

	void dismiss(UUID caseId, UUID actorId, String note, ClientInfo client);

	record DeskCase(UUID id, UUID scopeId, ReportTargetType targetType, UUID targetId, UUID targetAuthorId,
			int reportCount, String dominantReason, String contentTitle, String contentExcerpt,
			Instant lastReportedAt, boolean escalated) {
	}

}
