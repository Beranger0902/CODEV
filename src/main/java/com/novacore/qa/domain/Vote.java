package com.novacore.qa.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Vote d'un membre sur une question ou une réponse : {@code direction} vaut +1 ou -1. */
@Entity
@Table(name = "qa_votes")
public class Vote {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID questionId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private PostType targetType;

	@Column(nullable = false, updatable = false)
	private UUID targetId;

	@Column(nullable = false, updatable = false)
	private UUID voterId;

	@Column(nullable = false)
	private int direction;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private long version;

	protected Vote() {
	}

	public static Vote cast(UUID questionId, PostType targetType, UUID targetId, UUID voterId, int direction) {
		Vote vote = new Vote();
		vote.id = UUID.randomUUID();
		vote.questionId = questionId;
		vote.targetType = targetType;
		vote.targetId = targetId;
		vote.voterId = voterId;
		vote.direction = direction;
		return vote;
	}

	public void changeDirection(int direction) {
		this.direction = direction;
	}

	public PostType getTargetType() {
		return targetType;
	}

	public UUID getTargetId() {
		return targetId;
	}

	public int getDirection() {
		return direction;
	}

}
