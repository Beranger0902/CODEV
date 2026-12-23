package com.novacore.project.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MilestoneRepository extends JpaRepository<Milestone, UUID> {

	List<Milestone> findByProjectIdOrderByDisplayOrderAscCreatedAtAsc(UUID projectId);

	/** Jalons ouverts dus dans l'intervalle et pas encore rappelés (destinataires : les responsables). */
	@Query(value = """
			select m.id as id, m.project_id as projectId, m.title as title, null as recipientId, m.due_date as dueDate
			from milestones m
			where m.due_date between :from and :to and m.status = 'OPEN' and m.due_reminder_sent_at is null""",
			nativeQuery = true)
	List<TaskRepository.DueItem> dueSoon(LocalDate from, LocalDate to);

	@Modifying
	@Query(value = "update milestones set due_reminder_sent_at = :now where id in (:ids)", nativeQuery = true)
	void markReminded(Collection<UUID> ids, Instant now);

	@Modifying
	@Query(value = "update milestones set due_reminder_sent_at = null where id = :id", nativeQuery = true)
	void resetReminder(UUID id);

}
