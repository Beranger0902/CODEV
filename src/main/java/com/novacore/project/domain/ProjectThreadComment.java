package com.novacore.project.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "project_thread_comments")
public class ProjectThreadComment {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID threadId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false)
	private String body;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant editedAt;

	protected ProjectThreadComment() {
	}

	public ProjectThreadComment(UUID threadId, UUID authorId, String body, Instant now) {
		this.id = UUID.randomUUID();
		this.threadId = threadId;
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

	public UUID getThreadId() {
		return threadId;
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
