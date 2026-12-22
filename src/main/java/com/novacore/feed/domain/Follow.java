package com.novacore.feed.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Abonnement d'un membre aux publications d'un autre. */
@Entity
@Table(name = "feed_follows")
public class Follow {

	@EmbeddedId
	private Key id;

	@Column(nullable = false)
	private Instant createdAt;

	protected Follow() {
	}

	public Follow(UUID followerId, UUID followeeId, Instant now) {
		this.id = new Key(followerId, followeeId);
		this.createdAt = now;
	}

	public Key getId() {
		return id;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	@Embeddable
	public record Key(@Column(name = "follower_id") UUID followerId, @Column(name = "followee_id") UUID followeeId)
			implements Serializable {
	}

}
