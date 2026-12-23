package com.novacore.project.domain;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProjectThreadRepository extends JpaRepository<ProjectThread, UUID> {

	Page<ProjectThread> findByProjectIdOrderByLastActivityAtDesc(UUID projectId, Pageable pageable);

	@Modifying
	@Query(value = """
			update project_threads set comment_count = comment_count + :delta,
			  last_activity_at = greatest(last_activity_at, :at) where id = :id""", nativeQuery = true)
	void addComments(UUID id, int delta, Instant at);

}
