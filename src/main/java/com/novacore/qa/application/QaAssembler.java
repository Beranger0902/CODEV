package com.novacore.qa.application;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.qa.application.QaViews.AnswerView;
import com.novacore.qa.application.QaViews.AuthorView;
import com.novacore.qa.application.QaViews.CommentView;
import com.novacore.qa.application.QaViews.QuestionDetail;
import com.novacore.qa.application.QaViews.QuestionSummary;
import com.novacore.qa.domain.Answer;
import com.novacore.qa.domain.Comment;
import com.novacore.qa.domain.PostType;
import com.novacore.qa.domain.Question;
import com.novacore.qa.domain.Vote;
import org.springframework.stereotype.Component;

/** Construit les vues API en résolvant comptes (identity) et technologies (catalog). */
@Component
class QaAssembler {

	private static final int EXCERPT_LENGTH = 200;

	private static final Comparator<Answer> ANSWER_ORDER = Comparator.comparing(Answer::isAccepted)
		.reversed()
		.thenComparing(Comparator.comparingInt(Answer::getScore).reversed())
		.thenComparing(Answer::getCreatedAt);

	private final Catalog catalog;

	private final Accounts accounts;

	QaAssembler(Catalog catalog, Accounts accounts) {
		this.catalog = catalog;
		this.accounts = accounts;
	}

	/** Cache de comptes à utiliser le temps d'une réponse (un même auteur apparaît souvent plusieurs fois). */
	Authors authors() {
		return new Authors();
	}

	QuestionSummary toSummary(Question question, Authors authors) {
		return new QuestionSummary(question.getId(), question.getTitle(), excerpt(question.getBody()),
				question.getStatus().name(), question.getCategory().name(), question.getScore(),
				question.getAnswerCount(), question.getViewCount(),
				question.getAcceptedAnswerId() != null, authors.of(question.getAuthorId()),
				catalog.technologies(question.getTechnologyIds()), List.copyOf(question.getTags()),
				question.getCreatedAt(), question.getLastActivityAt());
	}

	QuestionDetail toDetail(Question question, List<Answer> answers, List<Comment> comments, List<Vote> viewerVotes,
			Viewer viewer, long viewCount) {
		Authors authors = authors();
		Map<UUID, Integer> votesByTarget = viewerVotes.stream()
			.collect(Collectors.toMap(Vote::getTargetId, Vote::getDirection, (a, b) -> a));
		Map<UUID, List<CommentView>> commentsByTarget = comments.stream()
			.collect(Collectors.groupingBy(Comment::getTargetId,
					Collectors.mapping(c -> toCommentView(c, viewer, authors), Collectors.toList())));

		List<AnswerView> answerViews = answers.stream()
			.sorted(ANSWER_ORDER)
			.map(a -> toAnswerView(a, commentsByTarget.getOrDefault(a.getId(), List.of()),
					votesByTarget.getOrDefault(a.getId(), 0), viewer, authors))
			.toList();

		boolean author = viewer.is(question.getAuthorId());
		List<CommentView> questionComments = comments.stream()
			.filter(c -> c.getTargetType() == PostType.QUESTION)
			.map(c -> toCommentView(c, viewer, authors))
			.toList();

		return new QuestionDetail(question.getId(), question.getTitle(), question.getBody(),
				question.getCodeSnippet(), question.getErrorMessage(), question.getExpectedResult(),
				question.getAttempts(), question.getStatus().name(), question.getCategory().name(),
				question.getCloseReason(),
				question.getAcceptedAnswerId(), question.getScore(), viewCount, authors.of(question.getAuthorId()),
				catalog.technologies(question.getTechnologyIds()), List.copyOf(question.getTags()),
				votesByTarget.getOrDefault(question.getId(), 0), author, author && !question.isClosed(),
				viewer.moderator(), questionComments, answerViews, question.getCreatedAt(), question.getUpdatedAt());
	}

	AnswerView toAnswerView(Answer answer, List<CommentView> comments, int viewerVote, Viewer viewer,
			Authors authors) {
		boolean author = viewer.is(answer.getAuthorId());
		return new AnswerView(answer.getId(), answer.getQuestionId(), authors.of(answer.getAuthorId()),
				answer.getBody(), answer.getSourceUrl(), answer.getScore(), answer.isAccepted(), viewerVote, author,
				(author && !answer.isAccepted()) || viewer.moderator(), comments, answer.getCreatedAt(),
				answer.getUpdatedAt());
	}

	CommentView toCommentView(Comment comment, Viewer viewer, Authors authors) {
		return new CommentView(comment.getId(), authors.of(comment.getAuthorId()), comment.getBody(),
				comment.getCreatedAt(), viewer.is(comment.getAuthorId()) || viewer.moderator());
	}

	private static String excerpt(String body) {
		if (body.length() <= EXCERPT_LENGTH) {
			return body;
		}
		return body.substring(0, EXCERPT_LENGTH).stripTrailing() + "…";
	}

	final class Authors {

		private final Map<UUID, AuthorView> cache = new HashMap<>();

		AuthorView of(UUID id) {
			return cache.computeIfAbsent(id, key -> {
				AccountSummary account = accounts.findById(key).orElse(null);
				return new AuthorView(key, account != null ? account.username() : null,
						account != null ? account.displayName() : null);
			});
		}

	}

}
