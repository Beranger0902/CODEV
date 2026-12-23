package com.novacore.community.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Appartenance d'un membre à une communauté : rôle et statut (actif, en attente, exclu). */
@Entity
@Table(name = "community_members")
public class CommunityMember {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID communityId;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MemberRole role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MemberStatus status;

	@Column(nullable = false)
	private Instant joinedAt;

	protected CommunityMember() {
	}

	public CommunityMember(UUID communityId, UUID userId, MemberRole role, MemberStatus status, Instant now) {
		this.id = UUID.randomUUID();
		this.communityId = communityId;
		this.userId = userId;
		this.role = role;
		this.status = status;
		this.joinedAt = now;
	}

	public void activate(Instant now) {
		status = MemberStatus.ACTIVE;
		joinedAt = now;
	}

	public void ban() {
		status = MemberStatus.BANNED;
		role = MemberRole.MEMBER;
	}

	public void changeRole(MemberRole role) {
		this.role = role;
	}

	public boolean isActive() {
		return status == MemberStatus.ACTIVE;
	}

	public boolean canManage() {
		return isActive() && role.canManage();
	}

	public UUID getId() {
		return id;
	}

	public UUID getCommunityId() {
		return communityId;
	}

	public UUID getUserId() {
		return userId;
	}

	public MemberRole getRole() {
		return role;
	}

	public MemberStatus getStatus() {
		return status;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

}
