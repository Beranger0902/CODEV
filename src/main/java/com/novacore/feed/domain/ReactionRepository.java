package com.novacore.feed.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReactionRepository extends JpaRepository<Reaction, Reaction.Key> {

	/** Répartition des réactions par type, pour un lot de publications. */
	@Query("""
			select r.id.postId as postId, r.type as type, count(r) as total from Reaction r
			where r.id.postId in :postIds group by r.id.postId, r.type""")
	List<TypeCount> countByType(Collection<UUID> postIds);

	@Query("select r from Reaction r where r.id.userId = :userId and r.id.postId in :postIds")
	List<Reaction> ofUser(UUID userId, Collection<UUID> postIds);

	@Query("select r.id.postId from Reaction r where r.id.userId = :userId")
	List<UUID> postsReactedBy(UUID userId);

	@Modifying
	@Query("delete from Reaction r where r.id.userId = :userId")
	int deleteAllOf(UUID userId);

	interface TypeCount {

		UUID getPostId();

		ReactionType getType();

		long getTotal();

	}

}
