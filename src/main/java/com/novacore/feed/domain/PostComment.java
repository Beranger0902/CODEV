package com.novacore.feed.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Commentaire d'une publication ; une réponse porte l'identifiant du commentaire parent (un niveau). */
@Entity
@Table(name = "feed_comments")
public class PostComment {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID postId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(updatable = false)
	private UUID parentId;

	@Column(nullable = false)
	private String body;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant editedAt;

	protected PostComment() {
	}

	public PostComment(UUID postId, UUID authorId, UUID parentId, String body, Instant now) {
		this.id = UUID.randomUUID();
		this.postId = postId;
		this.authorId = authorId;
		this.parentId = parentId;
		this.body = body;
		this.createdAt = now;
	}

	public void edit(String body, Instant now) {
		this.body = body;
		this.editedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getPostId() {
		return postId;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public UUID getParentId() {
		return parentId;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

}
