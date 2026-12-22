package com.novacore.qa.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.catalog.TechnologyView;

public final class QaViews {

	private QaViews() {
	}

	public record AuthorView(UUID id, String username, String displayName) {
	}

	public record QuestionSummary(UUID id, String title, String excerpt, String status, String category,
			int score, int answerCount,
			long viewCount, boolean hasAcceptedAnswer, AuthorView author, List<TechnologyView> technologies,
			List<String> tags, Instant createdAt, Instant lastActivityAt) {
	}

	public record CommentView(UUID id, AuthorView author, String body, Instant createdAt, boolean canDelete) {
	}

	/**
	 * @param viewerVote vote du demandeur : 1, -1 ou 0
	 */
	public record AnswerView(UUID id, UUID questionId, AuthorView author, String body, String sourceUrl, int score,
			boolean accepted, int viewerVote, boolean canEdit, boolean canDelete, List<CommentView> comments,
			Instant createdAt, Instant updatedAt) {
	}

	/**
	 * Page complète d'une question. Les réponses sont triées : solution acceptée, puis score, puis ancienneté.
	 *
	 * @param canEdit le demandeur est l'auteur
	 * @param canAccept le demandeur peut choisir la solution (auteur, question non fermée)
	 * @param canModerate le demandeur est modérateur ou administrateur
	 */
	public record QuestionDetail(UUID id, String title, String body, String codeSnippet, String errorMessage,
			String expectedResult, String attempts, String status, String category, String closeReason,
			UUID acceptedAnswerId,
			int score, long viewCount, AuthorView author, List<TechnologyView> technologies, List<String> tags,
			int viewerVote, boolean canEdit, boolean canAccept, boolean canModerate, List<CommentView> comments,
			List<AnswerView> answers, Instant createdAt, Instant updatedAt) {
	}

	public record AnswerSummary(UUID id, UUID questionId, String questionTitle, int score, boolean accepted,
			Instant createdAt) {
	}

	/** Catégorie de question et son libellé, pour les formulaires et les filtres. */
	public record CategoryView(String code, String label) {
	}

	public record VoteResult(int score, int viewerVote) {
	}

}
