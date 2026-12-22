package com.novacore.qa.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Agrégat « question ». Les réponses, votes et commentaires sont des entités à part (hors agrégat).
 * <p>
 * Les compteurs ({@code score}, {@code answerCount}, {@code viewCount}) et {@code lastActivityAt} ne
 * sont jamais écrits par l'entité : ils sont modifiés par des UPDATE atomiques de
 * {@link QuestionRepository}, ce qui évite d'écraser un vote concurrent lors d'une modification.
 */
@Entity
@Table(name = "qa_questions")
public class Question {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID authorId;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private String body;

	private String codeSnippet;

	private String errorMessage;

	private String expectedResult;

	private String attempts;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private QuestionStatus status = QuestionStatus.OPEN;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private QuestionCategory category = QuestionCategory.OTHER;

	private String closeReason;

	private UUID closedBy;

	private UUID acceptedAnswerId;

	@Column(nullable = false, insertable = false, updatable = false)
	private int score;

	@Column(nullable = false, insertable = false, updatable = false)
	private int answerCount;

	@Column(nullable = false, insertable = false, updatable = false)
	private long viewCount;

	@Column(nullable = false, updatable = false)
	private Instant lastActivityAt;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "qa_question_technologies", joinColumns = @JoinColumn(name = "question_id"))
	@Column(name = "technology_id", nullable = false)
	private Set<UUID> technologyIds = new LinkedHashSet<>();

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "qa_question_tags", joinColumns = @JoinColumn(name = "question_id"))
	@Column(name = "tag", nullable = false)
	private Set<String> tags = new LinkedHashSet<>();

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private long version;

	protected Question() {
	}

	public static Question ask(UUID authorId, String title, String body, Instant now) {
		Question question = new Question();
		question.id = UUID.randomUUID();
		question.authorId = authorId;
		question.title = title;
		question.body = body;
		question.lastActivityAt = now;
		return question;
	}

	public void categorize(QuestionCategory category) {
		this.category = category;
	}

	public void updateContent(String title, String body, String codeSnippet, String errorMessage,
			String expectedResult, String attempts) {
		this.title = title;
		this.body = body;
		this.codeSnippet = codeSnippet;
		this.errorMessage = errorMessage;
		this.expectedResult = expectedResult;
		this.attempts = attempts;
	}

	public void replaceTechnologies(Collection<UUID> ids) {
		technologyIds.clear();
		technologyIds.addAll(ids);
	}

	public void replaceTags(Collection<String> newTags) {
		tags.clear();
		tags.addAll(newTags);
	}

	public boolean isAuthor(UUID userId) {
		return authorId.equals(userId);
	}

	public boolean isClosed() {
		return status == QuestionStatus.CLOSED;
	}

	/** Marque la réponse comme solution : la question devient résolue. */
	public void accept(UUID answerId) {
		if (isClosed()) {
			throw new IllegalStateException("Une question fermée ne peut pas recevoir de solution.");
		}
		this.acceptedAnswerId = answerId;
		this.status = QuestionStatus.RESOLVED;
	}

	/** Retire la solution acceptée : la question redevient ouverte (sauf si elle est fermée). */
	public void clearAcceptedAnswer() {
		this.acceptedAnswerId = null;
		if (status == QuestionStatus.RESOLVED) {
			this.status = QuestionStatus.OPEN;
		}
	}

	public void close(UUID closedBy, String reason) {
		this.status = QuestionStatus.CLOSED;
		this.closedBy = closedBy;
		this.closeReason = reason;
	}

	/** Rouvre la question : elle retrouve l'état « résolue » si une solution avait été acceptée. */
	public void reopen() {
		this.status = acceptedAnswerId != null ? QuestionStatus.RESOLVED : QuestionStatus.OPEN;
		this.closedBy = null;
		this.closeReason = null;
	}

	public UUID getId() {
		return id;
	}

	public UUID getAuthorId() {
		return authorId;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public String getCodeSnippet() {
		return codeSnippet;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public String getExpectedResult() {
		return expectedResult;
	}

	public String getAttempts() {
		return attempts;
	}

	public QuestionCategory getCategory() {
		return category;
	}

	public QuestionStatus getStatus() {
		return status;
	}

	public String getCloseReason() {
		return closeReason;
	}

	public UUID getClosedBy() {
		return closedBy;
	}

	public UUID getAcceptedAnswerId() {
		return acceptedAnswerId;
	}

	public int getScore() {
		return score;
	}

	public int getAnswerCount() {
		return answerCount;
	}

	public long getViewCount() {
		return viewCount;
	}

	public Instant getLastActivityAt() {
		return lastActivityAt;
	}

	public Set<UUID> getTechnologyIds() {
		return technologyIds;
	}

	public Set<String> getTags() {
		return tags;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
