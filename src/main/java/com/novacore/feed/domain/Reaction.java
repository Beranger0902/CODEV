package com.novacore.feed.domain;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "feed_reactions")
public class Reaction {

	@EmbeddedId
	private Key id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ReactionType type;

	@Column(nullable = false)
	private Instant createdAt;

	protected Reaction() {
	}

	public Reaction(UUID postId, UUID userId, ReactionType type, Instant now) {
		this.id = new Key(postId, userId);
		this.type = type;
		this.createdAt = now;
	}

	public void change(ReactionType type, Instant now) {
		this.type = type;
		this.createdAt = now;
	}

	public Key getId() {
		return id;
	}

	public ReactionType getType() {
		return type;
	}

	@Embeddable
	public record Key(@Column(name = "post_id") UUID postId, @Column(name = "user_id") UUID userId)
			implements Serializable {
	}

}
