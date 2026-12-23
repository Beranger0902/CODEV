package com.novacore.project.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Livrable du projet (version, démonstration, document), remplacé en bloc par les responsables. */
@Entity
@Table(name = "project_deliverables")
public class ProjectDeliverable {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID projectId;

	@Column(nullable = false)
	private String title;

	private String url;

	private String description;

	private LocalDate deliveredOn;

	@Column(nullable = false)
	private int displayOrder;

	protected ProjectDeliverable() {
	}

	public ProjectDeliverable(UUID projectId, String title, String url, String description, LocalDate deliveredOn,
			int displayOrder) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.title = title;
		this.url = url;
		this.description = description;
		this.deliveredOn = deliveredOn;
		this.displayOrder = displayOrder;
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

	public String getDescription() {
		return description;
	}

	public LocalDate getDeliveredOn() {
		return deliveredOn;
	}

	public int getDisplayOrder() {
		return displayOrder;
	}

}
