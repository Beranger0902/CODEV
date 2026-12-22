package com.novacore.qa.application;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.qa.domain.AnswerRepository;
import com.novacore.qa.domain.CommentRepository;
import com.novacore.qa.domain.QuestionRepository;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rend questions, réponses et commentaires signalables. Le retrait par la modération réutilise les
 * suppressions « modérateur » des services du module (règles, cascades et audit identiques).
 */
@Component
@Transactional
class QaReportableContent implements ReportableContent {

	private static final int EXCERPT = 400;

	private final QuestionRepository questions;

	private final AnswerRepository answers;

	private final CommentRepository comments;

	private final QuestionService questionService;

	private final AnswerService answerService;

	private final CommentService commentService;

	QaReportableContent(QuestionRepository questions, AnswerRepository answers, CommentRepository comments,
			QuestionService questionService, AnswerService answerService, CommentService commentService) {
		this.questions = questions;
		this.answers = answers;
		this.comments = comments;
		this.questionService = questionService;
		this.answerService = answerService;
		this.commentService = commentService;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return EnumSet.of(ReportTargetType.QUESTION, ReportTargetType.ANSWER, ReportTargetType.QA_COMMENT);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		return switch (type) {
			case QUESTION -> questions.findById(id)
				.map(q -> snapshot(q.getAuthorId(), q.getTitle(), q.getBody()));
			case ANSWER -> answers.findById(id)
				.map(a -> snapshot(a.getAuthorId(), titleOf(a.getQuestionId(), "Réponse à : "), a.getBody()));
			case QA_COMMENT -> comments.findById(id)
				.map(c -> snapshot(c.getAuthorId(), titleOf(c.getQuestionId(), "Commentaire sur : "), c.getBody()));
			default -> Optional.empty();
		};
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		Viewer moderator = new Viewer(moderatorId, true);
		switch (type) {
			case QUESTION -> questionService.delete(id, moderator, client);
			case ANSWER -> answerService.delete(id, moderator, client);
			case QA_COMMENT -> commentService.delete(id, moderator, client);
			default -> throw new IllegalArgumentException("Type non géré : " + type);
		}
		return RemovalOutcome.DELETED;
	}

	private String titleOf(UUID questionId, String prefix) {
		return questions.findById(questionId).map(q -> prefix + q.getTitle()).orElse(null);
	}

	private static ContentSnapshot snapshot(UUID authorId, String title, String body) {
		String excerpt = body == null || body.length() <= EXCERPT ? body : body.substring(0, EXCERPT) + "…";
		return new ContentSnapshot(authorId, title, excerpt, false, true, false);
	}

}
