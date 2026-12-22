package com.novacore.feed.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Publication du fil. Les compteurs (réactions, commentaires, partages) sont tenus par des UPDATE atomiques
 * et ne sont jamais écrits par le flush de l'entité.
 */
@Entity
@Table(name = "feed_posts")
public class Post {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PostType type;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PostCategory category = PostCategory.GENERAL;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PostVisibility visibility = PostVisibility.PUBLIC;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PostStatus status = PostStatus.DRAFT;

	private String body;

	private String linkUrl;

	private String linkTitle;

	private String linkDescription;

	private String linkSiteName;

	private UUID projectId;

	@Column(updatable = false)
	private UUID sharedPostId;

	@Column(nullable = false, insertable = false, updatable = false)
	private int reactionCount;

	@Column(nullable = false, insertable = false, updatable = false)
	private int commentCount;

	@Column(nullable = false, insertable = false, updatable = false)
	private int shareCount;

	private Instant pinnedAt;

	@Column(nullable = false)
	private boolean hiddenByModeration;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "feed_post_technologies", joinColumns = @JoinColumn(name = "post_id"))
	@Column(name = "technology_id", nullable = false)
	private Set<UUID> technologyIds = new LinkedHashSet<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant publishedAt;

	private Instant editedAt;

	@Version
	private long version;

	protected Post() {
	}

	public static Post draft(UUID authorId, Instant now) {
		Post post = new Post();
		post.id = UUID.randomUUID();
		post.authorId = authorId;
		post.createdAt = now;
		post.type = PostType.TEXT;
		return post;
	}

	/** Partage interne : publié immédiatement, il référence la publication d'origine. */
	public static Post share(UUID authorId, UUID originalId, String comment, PostVisibility visibility, Instant now) {
		Post post = draft(authorId, now);
		post.sharedPostId = originalId;
		post.type = PostType.SHARE;
		post.body = comment;
		post.visibility = visibility;
		post.status = PostStatus.PUBLISHED;
		post.publishedAt = now;
		return post;
	}

	/** Le contenu est validé en amont ; le type se déduit de ce qui est fourni. */
	public void updateContent(String body, PostCategory category, PostVisibility visibility, String linkUrl,
			LinkPreview preview, UUID projectId, boolean hasImages, Collection<UUID> technologyIds, Instant now) {
		this.body = body;
		this.category = category;
		this.visibility = visibility;
		if (isShare()) {
			// Un partage ne porte que son commentaire.
			markEdited(now);
			return;
		}
		this.linkUrl = linkUrl;
		this.linkTitle = preview == null ? null : preview.title();
		this.linkDescription = preview == null ? null : preview.description();
		this.linkSiteName = preview == null ? null : preview.siteName();
		this.projectId = projectId;
		this.technologyIds.clear();
		this.technologyIds.addAll(technologyIds);
		this.type = projectId != null ? PostType.PROJECT : hasImages ? PostType.IMAGE
				: linkUrl != null ? PostType.LINK : PostType.TEXT;
		markEdited(now);
	}

	public void publish(Instant now) {
		if (status == PostStatus.DRAFT) {
			status = PostStatus.PUBLISHED;
			publishedAt = now;
			editedAt = null;
		}
	}

	public void pin(Instant now) {
		pinnedAt = now;
	}

	public void unpin() {
		pinnedAt = null;
	}

	public void hideByModeration() {
		hiddenByModeration = true;
		pinnedAt = null;
	}

	public void restoreFromModeration() {
		hiddenByModeration = false;
	}

	public boolean isPublished() {
		return status == PostStatus.PUBLISHED;
	}

	public boolean isShare() {
		return sharedPostId != null || type == PostType.SHARE;
	}

	public boolean isAuthor(UUID userId) {
		return authorId.equals(userId);
	}

	private void markEdited(Instant now) {
		// Un brouillon n'a pas d'historique de modification visible.
		if (status == PostStatus.PUBLISHED) {
			editedAt = now;
		}
	}

	/** Aperçu d'un lien, récupéré par le serveur au moment de la publication. */
	public record LinkPreview(String title, String description, String siteName) {
	}

	public UUID getId() {
		return id;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public PostType getType() {
		return type;
	}

	public PostCategory getCategory() {
		return category;
	}

	public PostVisibility getVisibility() {
		return visibility;
	}

	public PostStatus getStatus() {
		return status;
	}

	public String getBody() {
		return body;
	}

	public String getLinkUrl() {
		return linkUrl;
	}

	public String getLinkTitle() {
		return linkTitle;
	}

	public String getLinkDescription() {
		return linkDescription;
	}

	public String getLinkSiteName() {
		return linkSiteName;
	}

	public UUID getProjectId() {
		return projectId;
	}

	public UUID getSharedPostId() {
		return sharedPostId;
	}

	public int getReactionCount() {
		return reactionCount;
	}

	public int getCommentCount() {
		return commentCount;
	}

	public int getShareCount() {
		return shareCount;
	}

	public Instant getPinnedAt() {
		return pinnedAt;
	}

	public boolean isHiddenByModeration() {
		return hiddenByModeration;
	}

	public Set<UUID> getTechnologyIds() {
		return technologyIds;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getPublishedAt() {
		return publishedAt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

}
