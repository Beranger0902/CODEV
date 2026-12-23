package com.novacore.shared.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AuditEntryRepository extends JpaRepository<AuditEntry, UUID> {

	/** Filtres facultatifs : identifiant nul ou texte vide ignorés ; {@code action} est un préfixe. */
	@Query(value = """
			select new com.novacore.shared.audit.AuditRecord(e.id, e.occurredAt, e.actorId, e.action, e.targetType,
			                                                 e.targetId, e.ipAddress, e.details)
			from AuditEntry e
			where (:actorId is null or e.actorId = :actorId)
			  and (:action = '' or e.action like concat(:action, '%'))
			  and (:targetType = '' or e.targetType = :targetType)
			  and (:targetId is null or e.targetId = :targetId)
			  and e.occurredAt >= :from and e.occurredAt < :to
			order by e.occurredAt desc""", countQuery = """
			select count(e) from AuditEntry e
			where (:actorId is null or e.actorId = :actorId)
			  and (:action = '' or e.action like concat(:action, '%'))
			  and (:targetType = '' or e.targetType = :targetType)
			  and (:targetId is null or e.targetId = :targetId)
			  and e.occurredAt >= :from and e.occurredAt < :to""")
	Page<AuditRecord> search(UUID actorId, String action, String targetType, UUID targetId, Instant from, Instant to,
			Pageable pageable);

	@Query("select distinct e.action from AuditEntry e order by e.action")
	List<String> distinctActions();

}
