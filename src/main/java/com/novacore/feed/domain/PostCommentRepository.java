package com.novacore.feed.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostCommentRepository extends JpaRepository<PostComment, UUID> {

	Page<PostComment> findByPostIdOrderByCreatedAtAsc(UUID postId, Pageable pageable);

	long countByParentId(UUID parentId);

	long countByAuthorIdAndCreatedAtAfter(UUID authorId, Instant after);

	@Query("select distinct c.postId from PostComment c where c.authorId = :authorId")
	List<UUID> postsCommentedBy(UUID authorId);

	/** Suppression en base : les réponses à ces commentaires partent avec (clé étrangère en cascade). */
	@Modifying
	@Query("delete from PostComment c where c.authorId = :authorId")
	int deleteAllOf(UUID authorId);

}
