package com.novacore.qa.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/** Réponse à une question. Le {@code score} est modifié uniquement par {@link AnswerRepository#addToScore}. */
@Entity
@Table(name = "qa_answers")
public class Answer {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID questionId;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false)
	private String body;

	private String sourceUrl;

	@Column(nullable = false, insertable = false, updatable = false)
	private int score;

	@Column(nullable = false)
	private boolean accepted;

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private long version;

	protected Answer() {
	}

	public static Answer create(UUID questionId, UUID authorId, String body, String sourceUrl) {
		Answer answer = new Answer();
		answer.id = UUID.randomUUID();
		answer.questionId = questionId;
		answer.authorId = authorId;
		answer.body = body;
		answer.sourceUrl = sourceUrl;
		return answer;
	}

	public void updateContent(String body, String sourceUrl) {
		this.body = body;
		this.sourceUrl = sourceUrl;
	}

	public void markAccepted(boolean accepted) {
		this.accepted = accepted;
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

	public UUID getAuthorId() {
		return authorId;
	}

	public String getBody() {
		return body;
	}

	public String getSourceUrl() {
		return sourceUrl;
	}

	public int getScore() {
		return score;
	}

	public boolean isAccepted() {
		return accepted;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
