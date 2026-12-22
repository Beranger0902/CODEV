package com.novacore.feed.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookmarkRepository extends JpaRepository<Bookmark, Bookmark.Key> {

	@Query("select b.id.postId from Bookmark b where b.id.userId = :userId and b.id.postId in :postIds")
	List<UUID> bookmarkedAmong(UUID userId, Collection<UUID> postIds);

	@Query("select b from Bookmark b where b.id.userId = :userId order by b.createdAt desc")
	Page<Bookmark> ofUser(UUID userId, Pageable pageable);

	@Modifying
	@Query("delete from Bookmark b where b.id.userId = :userId")
	int deleteAllOf(UUID userId);

}
