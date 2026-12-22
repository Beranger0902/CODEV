package com.novacore.feed.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PostImageRepository extends JpaRepository<PostImage, UUID> {

	List<PostImage> findByPostIdOrderByPositionAsc(UUID postId);

	List<PostImage> findByPostIdInOrderByPositionAsc(Collection<UUID> postIds);

	List<PostImage> findByPostIdIsNullAndCreatedAtBefore(Instant before);

	List<PostImage> findByUploaderId(UUID uploaderId);

	long countByUploaderIdAndCreatedAtAfter(UUID uploaderId, Instant after);

}
