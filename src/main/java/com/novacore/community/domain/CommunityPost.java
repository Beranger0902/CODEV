package com.novacore.community.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Publication d'une communauté : discussion, ressource ou annonce (épinglable). */
@Entity
@Table(name = "community_posts")
public class CommunityPost {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID communityId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PostKind kind;

	@Column(nullable = false)
	private String title;

	private String body;

	private String linkUrl;

	private Instant pinnedAt;

	@Column(nullable = false, insertable = false, updatable = false)
	private int commentCount;

	@Column(nullable = false)
	private boolean hiddenByModeration;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant editedAt;

	@Version
	private long version;

	protected CommunityPost() {
	}

	public CommunityPost(UUID communityId, UUID authorId, PostKind kind, String title, String body, String linkUrl,
			Instant now) {
		this.id = UUID.randomUUID();
		this.communityId = communityId;
		this.authorId = authorId;
		this.kind = kind;
		this.title = title;
		this.body = body;
		this.linkUrl = linkUrl;
		this.createdAt = now;
	}

	public void edit(String title, String body, String linkUrl, Instant now) {
		this.title = title;
		this.body = body;
		this.linkUrl = linkUrl;
		this.editedAt = now;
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

	public UUID getId() {
		return id;
	}

	public UUID getCommunityId() {
		return communityId;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public PostKind getKind() {
		return kind;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public String getLinkUrl() {
		return linkUrl;
	}

	public Instant getPinnedAt() {
		return pinnedAt;
	}

	public int getCommentCount() {
		return commentCount;
	}

	public boolean isHiddenByModeration() {
		return hiddenByModeration;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

}
