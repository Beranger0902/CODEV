package com.novacore.project.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TaskRepository extends JpaRepository<Task, UUID> {

	List<Task> findByProjectIdOrderByBoardOrderAscCreatedAtAsc(UUID projectId);

	List<Task> findByProjectIdAndStatus(UUID projectId, TaskStatus status);

	List<Task> findByMilestoneId(UUID milestoneId);

	long countByProjectIdAndStatus(UUID projectId, TaskStatus status);

	boolean existsByProjectIdAndAssigneeId(UUID projectId, UUID assigneeId);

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
