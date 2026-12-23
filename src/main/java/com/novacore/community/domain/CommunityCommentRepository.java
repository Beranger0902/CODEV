package com.novacore.community.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommunityCommentRepository extends JpaRepository<CommunityComment, UUID> {

	Page<CommunityComment> findByPostIdOrderByCreatedAtAsc(UUID postId, Pageable pageable);

	long countByAuthorIdAndCreatedAtAfter(UUID authorId, Instant after);

	/** Derniers commentaires d'une communauté, pour l'activité récente. */
	List<CommunityComment> findTop10ByPostIdInOrderByCreatedAtDesc(Collection<UUID> postIds);

	@Query("select distinct c.postId from CommunityComment c where c.authorId = :authorId")
	List<UUID> postsCommentedBy(UUID authorId);

	@Modifying
	@Query("delete from CommunityComment c where c.authorId = :authorId")
	int deleteAllOf(UUID authorId);

}
