package com.novacore.community.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "community_invitations")
public class CommunityInvitation {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID communityId;

	@Column(nullable = false, updatable = false)
	private UUID inviterId;

	@Column(nullable = false, updatable = false)
	private UUID inviteeId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private InvitationStatus status = InvitationStatus.PENDING;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant respondedAt;

	protected CommunityInvitation() {
	}

	public CommunityInvitation(UUID communityId, UUID inviterId, UUID inviteeId, Instant now) {
		this.id = UUID.randomUUID();
		this.communityId = communityId;
		this.inviterId = inviterId;
		this.inviteeId = inviteeId;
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

	public UUID getCommunityId() {
		return communityId;
	}

	public UUID getInviterId() {
		return inviterId;
	}

	public UUID getInviteeId() {
		return inviteeId;
	}

	public InvitationStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
