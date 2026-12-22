package com.novacore.feed.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.novacore.catalog.TechnologyView;

public final class FeedViews {

	private FeedViews() {
	}

	public record AuthorView(UUID id, String username, String displayName) {
	}

	public record LinkView(String url, String title, String description, String siteName) {
	}

	public record ImageView(UUID id, String url, int width, int height) {
	}

	public record ProjectView(UUID id, String name, String status, String summary, boolean recruiting) {
	}

	/**
	 * Publication vue par un lecteur donné.
	 *
	 * @param permalink lien direct (chemin du frontend) à partager
	 * @param sharedPost publication d'origine d'un partage, null si elle n'existe plus ou n'est pas visible
	 * @param reactions répartition des réactions par type
	 * @param viewerReaction réaction du lecteur, null s'il n'a pas réagi
	 * @param hiddenByModeration toujours false pour les autres que l'auteur (ils ne voient pas la publication)
	 */
	public record PostView(UUID id, String permalink, String type, String category, String visibility,
			String status, AuthorView author, String body, LinkView link, List<ImageView> images,
			List<TechnologyView> technologies, ProjectView project, PostView sharedPost, boolean sharedPostUnavailable,
			int reactionCount, Map<String, Long> reactions, String viewerReaction, int commentCount, int shareCount,
			boolean bookmarked, boolean pinned, boolean hiddenByModeration, Instant createdAt, Instant publishedAt,
			Instant editedAt, boolean canEdit) {
	}

	/** Tranche du fil ; {@code nextCursor} à renvoyer pour la suite, null s'il n'y en a plus. */
	public record FeedPage(List<PostView> items, String nextCursor) {
	}

	public record CommentView(UUID id, UUID postId, UUID parentId, AuthorView author, String body,
			Instant createdAt, Instant editedAt, boolean canEdit, boolean canDelete) {
	}

	public record ReactionSummary(UUID postId, int reactionCount, Map<String, Long> reactions,
			String viewerReaction) {
	}

	public record MemberCard(UUID id, String username, String displayName, Instant since) {
	}

	public record NetworkView(UUID userId, String username, long followers, long following,
			boolean followedByViewer, boolean followsViewer) {
	}

	public record ImageUpload(UUID id, String url, int width, int height) {
	}

	/**
	 * Tableau de bord du membre connecté. Les communautés (§6) et les notifications (§9) s'y ajouteront
	 * avec leurs modules.
	 */
	public record Dashboard(PostStats posts, NetworkStats network, ProjectStats projects, QaStatsView qa) {
	}

	public record PostStats(long published, long drafts, long reactionsReceived, long commentsReceived) {
	}

	public record NetworkStats(long followers, long following) {
	}

	public record ProjectStats(long total, List<ProjectLine> active) {
	}

	public record ProjectLine(UUID id, String name, String status, String role, long completedTasks) {
	}

	public record QaStatsView(long questions, long answers, long acceptedAnswers) {
	}

}
