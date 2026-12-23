package com.novacore.qa.application;

import java.util.UUID;

import com.novacore.qa.application.QaViews.CommentView;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.qa.domain.Answer;
import com.novacore.qa.domain.Comment;
import com.novacore.qa.domain.CommentRepository;
import com.novacore.qa.domain.PostType;
import com.novacore.qa.domain.Question;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Commentaires courts (demande de précision, remerciement) sur une question ou une réponse. */
@Service
@Transactional
public class CommentService {

	static final int MAX_COMMENTS_PER_POST = 100;

	private final CommentRepository comments;

	private final QuestionService questionService;

	private final AnswerService answerService;

	private final QaAssembler assembler;

	private final AuditLogger audit;

	private final Notifier notifier;

	CommentService(CommentRepository comments, QuestionService questionService, AnswerService answerService,
			QaAssembler assembler, AuditLogger audit, Notifier notifier) {
		this.comments = comments;
		this.questionService = questionService;
		this.answerService = answerService;
		this.assembler = assembler;
		this.audit = audit;
		this.notifier = notifier;
	}

	public CommentView commentQuestion(UUID questionId, Viewer author, String body) {
		Question question = questionService.load(questionId);
		CommentView view = add(question.getId(), PostType.QUESTION, question.getId(), author, body);
		notifier.notify(new Notice(question.getAuthorId(), author.id(), "QA_COMMENT",
				"Nouveau commentaire sur votre question", question.getTitle(), "/questions/" + questionId));
		return view;
	}

	public CommentView commentAnswer(UUID answerId, Viewer author, String body) {
		Answer answer = answerService.load(answerId);
		CommentView view = add(answer.getQuestionId(), PostType.ANSWER, answerId, author, body);
		notifier.notify(new Notice(answer.getAuthorId(), author.id(), "QA_COMMENT",
				"Nouveau commentaire sur votre réponse", null, "/questions/" + answer.getQuestionId()));
		return view;
	}

	public void delete(UUID commentId, Viewer viewer, ClientInfo client) {
		Comment comment = comments.findById(commentId)
			.orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Commentaire introuvable."));
		if (!comment.isAuthor(viewer.id()) && !viewer.moderator()) {
			throw ApiException.forbidden("NOT_COMMENT_AUTHOR", "Seul l'auteur peut supprimer son commentaire.");
		}
		comments.delete(comment);
		audit.record(viewer.id(), "QA_COMMENT_DELETED", "QA_COMMENT", commentId, client);
	}

	private CommentView add(UUID questionId, PostType type, UUID targetId, Viewer author, String body) {
		String text = QaSupport.requireText(body, "INVALID_BODY", "Le commentaire est vide.");
		if (comments.countByTargetTypeAndTargetId(type, targetId) >= MAX_COMMENTS_PER_POST) {
			throw ApiException.conflict("TOO_MANY_COMMENTS",
					"Ce contenu a atteint le nombre maximal de commentaires. Proposez plutôt une réponse.");
		}
		Comment comment = Comment.create(questionId, type, targetId, author.id(), text);
		comments.saveAndFlush(comment);
		return assembler.toCommentView(comment, author, assembler.authors());
	}

}
