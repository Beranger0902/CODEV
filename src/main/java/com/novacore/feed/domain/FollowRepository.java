package com.novacore.feed.domain;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

	@Query("select f from Follow f where f.id.followeeId = :userId order by f.createdAt desc")
	Page<Follow> followersOf(UUID userId, Pageable pageable);

	@Query("select f from Follow f where f.id.followerId = :userId order by f.createdAt desc")
	Page<Follow> followingOf(UUID userId, Pageable pageable);

	@Query("select count(f) from Follow f where f.id.followeeId = :userId")
	long countFollowers(UUID userId);

	@Query("select count(f) from Follow f where f.id.followerId = :userId")
	long countFollowing(UUID userId);

	@Modifying
	@Query("delete from Follow f where f.id.followerId = :userId or f.id.followeeId = :userId")
	int deleteAllOf(UUID userId);

}
