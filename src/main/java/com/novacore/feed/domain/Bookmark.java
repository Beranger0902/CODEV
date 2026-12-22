package com.novacore.feed.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Publication enregistrée dans les favoris d'un membre (visible de lui seul). */
@Entity
@Table(name = "feed_bookmarks")
public class Bookmark {

	@EmbeddedId
	private Key id;

	@Column(nullable = false)
	private Instant createdAt;

	protected Bookmark() {
	}

	public Bookmark(UUID userId, UUID postId, Instant now) {
		this.id = new Key(userId, postId);
		this.createdAt = now;
	}

	public Key getId() {
		return id;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	@Embeddable
	public record Key(@Column(name = "user_id") UUID userId, @Column(name = "post_id") UUID postId)
			implements Serializable {
	}

}
