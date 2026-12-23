package com.novacore.community.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "community_comments")
public class CommunityComment {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID postId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false)
	private String body;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant editedAt;

	protected CommunityComment() {
	}

	public CommunityComment(UUID postId, UUID authorId, String body, Instant now) {
		this.id = UUID.randomUUID();
		this.postId = postId;
		this.authorId = authorId;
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
