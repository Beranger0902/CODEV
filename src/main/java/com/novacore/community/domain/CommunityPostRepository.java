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

public interface CommunityPostRepository extends JpaRepository<CommunityPost, UUID> {

	/** Publications d'une communauté : annonces épinglées d'abord, puis les plus récentes. */
	@Query("""
			select p from CommunityPost p
			where p.communityId = :communityId and p.hiddenByModeration = false
			  and (:kind is null or p.kind = :kind)
			order by case when p.pinnedAt is null then 1 else 0 end, p.pinnedAt desc, p.createdAt desc""")
	Page<CommunityPost> feed(UUID communityId, PostKind kind, Pageable pageable);

	long countByCommunityIdAndPinnedAtIsNotNull(UUID communityId);

	long countByAuthorIdAndCreatedAtAfter(UUID authorId, Instant after);

	List<CommunityPost> findTop10ByCommunityIdAndHiddenByModerationFalseOrderByCreatedAtDesc(UUID communityId);

	List<CommunityPost> findByAuthorId(UUID authorId);

	@Query("select p.id from CommunityPost p where p.communityId = :communityId")
	List<UUID> idsOf(UUID communityId);

	@Modifying
	@Query(value = "update community_posts set comment_count = comment_count + :delta where id = :id",
			nativeQuery = true)
	void addComments(UUID id, int delta);

	@Modifying
	@Query(value = """
			update community_posts p set comment_count = (select count(*) from community_comments c where c.post_id = p.id)
			where p.id in (:ids)""", nativeQuery = true)
	void recount(Collection<UUID> ids);

}
