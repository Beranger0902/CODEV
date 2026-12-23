package com.novacore.moderation.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.novacore.moderation.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ModerationCaseRepository extends JpaRepository<ModerationCase, UUID> {

	Optional<ModerationCase> findByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, UUID targetId,
			CaseStatus status);

	/** File de modération ; un paramètre nul désactive le filtre correspondant. */
	@Query("""
			select c from ModerationCase c
			where (:status is null or c.status = :status)
			  and (:targetType is null or c.targetType = :targetType)
			  and (:escalated is null or c.escalated = :escalated)""")
	Page<ModerationCase> queue(CaseStatus status, ReportTargetType targetType, Boolean escalated, Pageable pageable);

	/** Dossiers d'un espace délégué (communauté), les plus récemment signalés d'abord. */
	@Query("""
			select c from ModerationCase c where c.scopeId = :scopeId and c.status = :status
			order by c.lastReportedAt desc""")
	Page<ModerationCase> inScope(UUID scopeId, CaseStatus status, Pageable pageable);

	/** Antécédents : dossiers ayant abouti à une mesure contre cet auteur. */
	long countByTargetAuthorIdAndStatus(UUID targetAuthorId, CaseStatus status);

	@Modifying(flushAutomatically = true, clearAutomatically = false)
	@Query(value = """
			update moderation_cases set report_count = report_count + 1, last_reported_at = :at
			where id = :id""", nativeQuery = true)
	void addReport(UUID id, Instant at);

}
