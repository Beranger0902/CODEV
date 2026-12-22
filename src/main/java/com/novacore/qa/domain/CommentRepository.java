package com.novacore.qa.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

	List<Comment> findByQuestionIdOrderByCreatedAtAsc(UUID questionId);

	List<Comment> findByTargetTypeAndTargetIdOrderByCreatedAtAsc(PostType targetType, UUID targetId);

	long countByTargetTypeAndTargetId(PostType targetType, UUID targetId);

	@Modifying
	@Query("delete from Comment c where c.targetType = :targetType and c.targetId = :targetId")
	void deleteByTarget(PostType targetType, UUID targetId);

}
