package com.novacore.feed.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, UUID> {

	/**
	 * Fil chronologique, chargé par tranches : le curseur ({@code before}, {@code beforeId}) désigne la
	 * dernière publication déjà reçue, l'identifiant départageant deux publications de la même date.
	 * Un filtre nul est ignoré ; {@code followerId} restreint aux abonnements de ce membre (et à lui-même).
	 * {@code members} : le lecteur est connecté et voit aussi les publications réservées aux membres.
	 */
	@Query("""
			select p from Post p
			where p.status = com.novacore.feed.domain.PostStatus.PUBLISHED
			  and p.hiddenByModeration = false
			  and (p.publishedAt < :before or (p.publishedAt = :before and p.id < :beforeId))
			  and (:members = true or p.visibility = com.novacore.feed.domain.PostVisibility.PUBLIC)
			  and (:type is null or p.type = :type)
			  and (:category is null or p.category = :category)
			  and (:technologyId is null or :technologyId member of p.technologyIds)
			  and (:followerId is null or p.authorId = :followerId
			       or p.authorId in (select f.id.followeeId from Follow f where f.id.followerId = :followerId))
			order by p.publishedAt desc, p.id desc""")
	List<Post> timeline(Instant before, UUID beforeId, boolean members, PostType type, PostCategory category,
			UUID technologyId, UUID followerId, Pageable pageable);

	/** Publications d'un membre sur son profil : épinglées d'abord, puis de la plus récente à la plus ancienne. */
	@Query("""
			select p from Post p
			where p.authorId = :authorId
			  and p.status = com.novacore.feed.domain.PostStatus.PUBLISHED
			  and p.hiddenByModeration = false
			  and (:members = true or p.visibility = com.novacore.feed.domain.PostVisibility.PUBLIC)
			order by case when p.pinnedAt is null then 1 else 0 end, p.pinnedAt desc, p.publishedAt desc""")
	Page<Post> profilePosts(UUID authorId, boolean members, Pageable pageable);

	Page<Post> findByAuthorIdAndStatus(UUID authorId, PostStatus status, Pageable pageable);

	List<Post> findByAuthorId(UUID authorId);

	long countByAuthorIdAndPinnedAtIsNotNull(UUID authorId);

	long countByAuthorIdAndCreatedAtAfter(UUID authorId, Instant after);

	long countByAuthorIdAndStatus(UUID authorId, PostStatus status);

	@Query("""
			select coalesce(sum(p.reactionCount), 0) from Post p
			where p.authorId = :authorId and p.status = com.novacore.feed.domain.PostStatus.PUBLISHED""")
	long reactionsReceived(UUID authorId);

	@Query("""
			select coalesce(sum(p.commentCount), 0) from Post p
			where p.authorId = :authorId and p.status = com.novacore.feed.domain.PostStatus.PUBLISHED""")
	long commentsReceived(UUID authorId);

	@Modifying
	@Query(value = "update feed_posts set reaction_count = reaction_count + :delta where id = :id", nativeQuery = true)
	void addReactions(UUID id, int delta);

	@Modifying
	@Query(value = "update feed_posts set comment_count = comment_count + :delta where id = :id", nativeQuery = true)
	void addComments(UUID id, int delta);

	@Modifying
	@Query(value = "update feed_posts set share_count = share_count + :delta where id = :id", nativeQuery = true)
	void addShares(UUID id, int delta);

	/** Compteurs à jour lus en base (l'entité chargée peut les avoir en retard). */
	@Query(value = "select reaction_count as reactions, comment_count as comments, share_count as shares "
			+ "from feed_posts where id = :id", nativeQuery = true)
	Counters countersOf(UUID id);

	/** Recalcule les compteurs (après la suppression d'un compte qui avait réagi, commenté ou partagé). */
	@Modifying
	@Query(value = """
			update feed_posts p set
			  reaction_count = (select count(*) from feed_reactions r where r.post_id = p.id),
			  comment_count = (select count(*) from feed_comments c where c.post_id = p.id),
			  share_count = (select count(*) from feed_posts s where s.shared_post_id = p.id)
			where p.id in (:ids)""", nativeQuery = true)
	void recount(Collection<UUID> ids);

	interface Counters {

		int getReactions();

		int getComments();

		int getShares();

	}

}
