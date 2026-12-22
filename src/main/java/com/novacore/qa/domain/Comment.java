package com.novacore.qa.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

/** Commentaire court sur une question ou une réponse. */
@Entity
@Table(name = "qa_comments")
public class Comment {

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
	private UUID authorId;

	@Column(nullable = false)
	private String body;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Comment() {
	}

	public static Comment create(UUID questionId, PostType targetType, UUID targetId, UUID authorId, String body) {
		Comment comment = new Comment();
		comment.id = UUID.randomUUID();
		comment.questionId = questionId;
		comment.targetType = targetType;
		comment.targetId = targetId;
		comment.authorId = authorId;
		comment.body = body;
		return comment;
	}

	public boolean isAuthor(UUID userId) {
		return authorId.equals(userId);
	}

	public UUID getId() {
		return id;
	}

	public UUID getQuestionId() {
		return questionId;
	}

	public PostType getTargetType() {
		return targetType;
	}

	public UUID getTargetId() {
		return targetId;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
