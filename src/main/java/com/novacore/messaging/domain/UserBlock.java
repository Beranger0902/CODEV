package com.novacore.messaging.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_blocks")
public class UserBlock {

	@EmbeddedId
	private Key id;

	@Column(nullable = false)
	private Instant createdAt;

	protected UserBlock() {
	}

	public UserBlock(UUID blockerId, UUID blockedId, Instant now) {
		this.id = new Key(blockerId, blockedId);
		this.createdAt = now;
	}

	public Key getId() {
		return id;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	@Embeddable
	public record Key(@Column(name = "blocker_id") UUID blockerId, @Column(name = "blocked_id") UUID blockedId)
			implements Serializable {
	}

}
