package com.novacore.project.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Invitation d'un membre par les responsables du projet ; acceptée, elle fait de lui un contributeur. */
@Entity
@Table(name = "project_invitations")
public class ProjectInvitation {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID projectId;

	@Column(nullable = false, updatable = false)
	private UUID inviterId;

	@Column(nullable = false, updatable = false)
	private UUID inviteeId;

	@Column(updatable = false)
	private UUID roleId;

	@Column(updatable = false)
	private String message;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private InvitationStatus status = InvitationStatus.PENDING;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant respondedAt;

	protected ProjectInvitation() {
	}

	public ProjectInvitation(UUID projectId, UUID inviterId, UUID inviteeId, UUID roleId, String message, Instant now) {
		this.id = UUID.randomUUID();
		this.projectId = projectId;
		this.inviterId = inviterId;
		this.inviteeId = inviteeId;
		this.roleId = roleId;
		this.message = message;
		this.createdAt = now;
	}

	public void close(InvitationStatus outcome, Instant now) {
		if (status != InvitationStatus.PENDING) {
			throw new IllegalStateException("Invitation déjà traitée.");
		}
		status = outcome;
		respondedAt = now;
	}

	public boolean isPending() {
		return status == InvitationStatus.PENDING;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProjectId() {
		return projectId;
	}

	public UUID getInviterId() {
		return inviterId;
	}

	public UUID getInviteeId() {
		return inviteeId;
	}

	public UUID getRoleId() {
		return roleId;
	}

	public String getMessage() {
		return message;
	}

	public InvitationStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getRespondedAt() {
		return respondedAt;
	}

}
