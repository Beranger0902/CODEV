package com.novacore.project.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, UUID> {

	List<Task> findByProjectIdOrderByBoardOrderAscCreatedAtAsc(UUID projectId);

	List<Task> findByProjectIdAndStatus(UUID projectId, TaskStatus status);

	List<Task> findByMilestoneId(UUID milestoneId);

	long countByProjectIdAndStatus(UUID projectId, TaskStatus status);

	boolean existsByProjectIdAndAssigneeId(UUID projectId, UUID assigneeId);

	/** Tâches assignées, non terminées, dues dans l'intervalle et pas encore rappelées. */
	@Query(value = """
			select t.id as id, t.project_id as projectId, t.title as title, t.assignee_id as recipientId,
			       t.due_date as dueDate
			from tasks t
			where t.due_date between :from and :to and t.status <> 'DONE' and t.assignee_id is not null
			  and t.due_reminder_sent_at is null""", nativeQuery = true)
	List<DueItem> dueSoon(LocalDate from, LocalDate to);

	@Modifying
	@Query(value = "update tasks set due_reminder_sent_at = :now where id in (:ids)", nativeQuery = true)
	void markReminded(Collection<UUID> ids, Instant now);

	/** Échéance modifiée : un nouveau rappel sera envoyé. */
	@Modifying
	@Query(value = "update tasks set due_reminder_sent_at = null where id = :id", nativeQuery = true)
	void resetReminder(UUID id);

	interface DueItem {

		UUID getId();

		UUID getProjectId();

		String getTitle();

		UUID getRecipientId();

		LocalDate getDueDate();

	}

	/** Compte supprimé : ses tâches redeviennent non assignées. */
	@Modifying
	@Query("update Task t set t.assigneeId = null where t.assigneeId = :userId")
	int unassignAll(UUID userId);

	/** Tâches terminées assignées à un membre, par projet (contributions affichées sur son profil). */
	@Query("""
			select t.projectId as projectId, count(t) as total from Task t
			where t.assigneeId = :userId and t.status = com.novacore.project.domain.TaskStatus.DONE
			group by t.projectId""")
	List<ProjectTaskCount> countDoneByAssignee(UUID userId);

	interface ProjectTaskCount {

		UUID getProjectId();

		long getTotal();

	}

}
