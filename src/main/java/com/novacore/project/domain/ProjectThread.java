package com.novacore.project.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Fil de discussion de l'espace d'équipe (réservé aux membres du projet). */
@Entity
@Table(name = "project_threads")
public class ProjectThread {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID projectId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false)
	private String title;

	private String body;

	/** Tenu par UPDATE atomique. */
	@Column(nullable = false, insertable = false, updatable = false)
	private int commentCount;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	/** Tenu par UPDATE atomique à chaque commentaire. */
	@Column(nullable = false, updatable = false)
	private Instant lastActivityAt;

	private Instant editedAt;

	protected ProjectThread() {
	}

	public ProjectThread(UUID projectId, UUID authorId, String title, String body, Instant now) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.authorId = authorId;
		this.title = title;
		this.body = body;
		this.createdAt = now;
		this.lastActivityAt = now;
	}

	public void edit(String title, String body, Instant now) {
		this.title = title;
		this.body = body;
		this.editedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProjectId() {
		return projectId;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public int getCommentCount() {
		return commentCount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getLastActivityAt() {
		return lastActivityAt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

}
