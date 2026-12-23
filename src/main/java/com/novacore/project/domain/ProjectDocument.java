package com.novacore.project.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Document de référence de l'équipe, partagé sous forme de lien. */
@Entity
@Table(name = "project_documents")
public class ProjectDocument {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID projectId;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private String url;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private DocumentKind kind;

	@Column(nullable = false, updatable = false)
	private UUID addedBy;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected ProjectDocument() {
	}

	public ProjectDocument(UUID projectId, String title, String url, DocumentKind kind, UUID addedBy, Instant now) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.title = title;
		this.url = url;
		this.kind = kind;
		this.addedBy = addedBy;
		this.createdAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProjectId() {
		return projectId;
	}

	public String getTitle() {
		return title;
	}

	public String getUrl() {
		return url;
	}

	public DocumentKind getKind() {
		return kind;
	}

	public UUID getAddedBy() {
		return addedBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
