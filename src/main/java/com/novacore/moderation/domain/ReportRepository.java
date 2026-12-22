package com.novacore.moderation.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReportRepository extends JpaRepository<Report, UUID> {

	boolean existsByCaseIdAndReporterId(UUID caseId, UUID reporterId);

	List<Report> findByCaseIdOrderByCreatedAtAsc(UUID caseId);

	long countByReporterIdAndCreatedAtAfter(UUID reporterId, Instant after);

	Page<Report> findByReporterId(UUID reporterId, Pageable pageable);

	/** Nombre de signalements par motif pour un lot de dossiers (motif dominant affiché dans la file). */
	@Query("""
			select r.caseId as caseId, r.reason as reason, count(r) as total from Report r
			where r.caseId in :caseIds group by r.caseId, r.reason""")
	List<ReasonCount> countReasons(Collection<UUID> caseIds);

	interface ReasonCount {

		UUID getCaseId();

		ReportReason getReason();

		long getTotal();

	}

}
