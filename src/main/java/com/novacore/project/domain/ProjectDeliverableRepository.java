package com.novacore.project.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProjectDeliverableRepository extends JpaRepository<ProjectDeliverable, UUID> {

	List<ProjectDeliverable> findByProjectIdOrderByDisplayOrderAsc(UUID projectId);

	@Modifying(flushAutomatically = true)
	@Query("delete from ProjectDeliverable d where d.projectId = :projectId")
	int deleteAllOf(UUID projectId);

}
