package com.novacore.qa.application;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.Accounts;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.qa.application.QaInputs.AnswerInput;
import com.novacore.qa.application.QaViews.AnswerSummary;
import com.novacore.qa.application.QaViews.AnswerView;
import com.novacore.qa.application.QaViews.QuestionDetail;
import com.novacore.qa.domain.Answer;
import com.novacore.qa.domain.AnswerRepository;
import com.novacore.qa.domain.CommentRepository;
import com.novacore.qa.domain.PostType;
import com.novacore.qa.domain.Question;
import com.novacore.qa.domain.QuestionRepository;
import com.novacore.qa.domain.Vote;
import com.novacore.qa.domain.VoteRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AnswerService {

	static final int MIN_BODY_LENGTH = 15;

	private final AnswerRepository answers;

	private final QuestionRepository questions;

	private final QuestionService questionService;

	private final CommentRepository comments;

	private final VoteRepository votes;

	private final QaAssembler assembler;

	private final AuditLogger audit;

	private final Accounts accounts;

	private final Notifier notifier;

	private final Clock clock;

	AnswerService(AnswerRepository answers, QuestionRepository questions, QuestionService questionService,
			CommentRepository comments, VoteRepository votes, QaAssembler assembler, AuditLogger audit,
			Accounts accounts, Notifier notifier, Clock clock) {
		this.answers = answers;
		this.questions = questions;
		this.questionService = questionService;
		this.comments = comments;
		this.votes = votes;
		this.assembler = assembler;
		this.audit = audit;
		this.accounts = accounts;
		this.notifier = notifier;
		this.clock = clock;
	}

	public AnswerView answer(UUID questionId, Viewer author, AnswerInput input) {
		Question question = questionService.load(questionId);
		if (question.isClosed()) {
			throw ApiException.conflict("QUESTION_CLOSED", "Cette question est fermée : elle n'accepte plus de réponses.");
		}
		Answer answer = Answer.create(questionId, author.id(), requireBody(input),
				QaSupport.httpUrlOrNull(input.sourceUrl()));
		answers.saveAndFlush(answer);
		questions.addToAnswerCount(questionId, 1, clock.instant());
		notifier.notify(new Notice(question.getAuthorId(), author.id(), "QA_ANSWER", "Nouvelle réponse à votre question",
				question.getTitle(), "/questions/" + questionId));
		return view(answer, author);
	}

	public AnswerView update(UUID answerId, Viewer viewer, AnswerInput input) {
		Answer answer = load(answerId);
		if (!answer.isAuthor(viewer.id())) {
			throw ApiException.forbidden("NOT_ANSWER_AUTHOR", "Seul l'auteur peut modifier sa réponse.");
		}
		answer.updateContent(requireBody(input), QaSupport.httpUrlOrNull(input.sourceUrl()));
		answers.flush();
		questions.touch(answer.getQuestionId(), clock.instant());
		return view(answer, viewer);
	}

	/** Une solution acceptée ne peut être retirée que par un modérateur (elle sert de référence). */
	public void delete(UUID answerId, Viewer viewer, ClientInfo client) {
		Answer answer = load(answerId);
		if (!answer.isAuthor(viewer.id()) && !viewer.moderator()) {
			throw ApiException.forbidden("NOT_ANSWER_AUTHOR", "Seul l'auteur peut supprimer sa réponse.");
		}
		if (answer.isAccepted() && !viewer.moderator()) {
			throw ApiException.conflict("ANSWER_ACCEPTED", "Une réponse acceptée comme solution ne peut pas être supprimée.");
		}
		Question question = questionService.load(answer.getQuestionId());
		if (answer.isAccepted()) {
			question.clearAcceptedAnswer();
		}
		votes.deleteByTarget(PostType.ANSWER, answerId);
		comments.deleteByTarget(PostType.ANSWER, answerId);
		answers.delete(answer);
		answers.flush();
		questions.addToAnswerCount(question.getId(), -1, question.getLastActivityAt());
		audit.record(viewer.id(), "ANSWER_DELETED", "ANSWER", answerId, client);
	}

	/** L'auteur de la question choisit la solution ; elle remplace la précédente s'il y en avait une. */
	public QuestionDetail accept(UUID answerId, Viewer viewer, ClientInfo client) {
		Answer answer = load(answerId);
		Question question = loadAsQuestionAuthor(answer, viewer);
		if (question.isClosed()) {
			throw ApiException.conflict("QUESTION_CLOSED", "Une question fermée ne peut pas recevoir de solution.");
		}
		if (!answer.isAccepted()) {
			answers.findByQuestionIdAndAcceptedTrue(question.getId()).ifPresent(previous -> {
				previous.markAccepted(false);
				answers.saveAndFlush(previous); // libère l'index « une seule solution » avant d'en poser une autre
			});
			answer.markAccepted(true);
			question.accept(answerId);
			notifier.notify(new Notice(answer.getAuthorId(), viewer.id(), "QA_ANSWER_ACCEPTED",
					"Votre réponse a été choisie comme solution", question.getTitle(), "/questions/" + question.getId()));
			questions.touch(question.getId(), clock.instant());
			audit.record(viewer.id(), "ANSWER_ACCEPTED", "ANSWER", answerId, client);
		}
		return questionService.detail(question, viewer, question.getViewCount());
	}

	public QuestionDetail unaccept(UUID answerId, Viewer viewer, ClientInfo client) {
		Answer answer = load(answerId);
		Question question = loadAsQuestionAuthor(answer, viewer);
		if (answer.isAccepted()) {
			answer.markAccepted(false);
			question.clearAcceptedAnswer();
			audit.record(viewer.id(), "ANSWER_UNACCEPTED", "ANSWER", answerId, client);
		}
		return questionService.detail(question, viewer, question.getViewCount());
	}

	/** Historique public des réponses d'un membre actif. */
	@Transactional(readOnly = true)
	public Page<AnswerSummary> byUsername(String username, Pageable pageable) {
		return byAuthor(QuestionService.activeMember(accounts, username), pageable);
	}

	@Transactional(readOnly = true)
	public Page<AnswerSummary> byAuthor(UUID authorId, Pageable pageable) {
		Page<Answer> page = answers.findByAuthorId(authorId, pageable);
		Map<UUID, String> titles = questions
			.findAllById(page.getContent().stream().map(Answer::getQuestionId).distinct().toList())
			.stream()
			.collect(Collectors.toMap(Question::getId, Question::getTitle));
		return page.map(a -> new AnswerSummary(a.getId(), a.getQuestionId(), titles.get(a.getQuestionId()),
				a.getScore(), a.isAccepted(), a.getCreatedAt()));
	}

	// --- helpers ---

	Answer load(UUID answerId) {
		return answers.findById(answerId)
			.orElseThrow(() -> ApiException.notFound("ANSWER_NOT_FOUND", "Réponse introuvable."));
	}

	private Question loadAsQuestionAuthor(Answer answer, Viewer viewer) {
		Question question = questionService.load(answer.getQuestionId());
		if (!question.isAuthor(viewer.id())) {
			throw ApiException.forbidden("NOT_QUESTION_AUTHOR",
					"Seul l'auteur de la question peut choisir la solution.");
		}
		return question;
	}

	private AnswerView view(Answer answer, Viewer viewer) {
		var authors = assembler.authors();
		var commentViews = comments.findByTargetTypeAndTargetIdOrderByCreatedAtAsc(PostType.ANSWER, answer.getId())
			.stream()
			.map(c -> assembler.toCommentView(c, viewer, authors))
			.toList();
		int viewerVote = viewer.isAuthenticated() ? votes
			.findByTargetTypeAndTargetIdAndVoterId(PostType.ANSWER, answer.getId(), viewer.id())
			.map(Vote::getDirection)
			.orElse(0) : 0;
		return assembler.toAnswerView(answer, commentViews, viewerVote, viewer, authors);
	}

	private static String requireBody(AnswerInput input) {
		String body = QaSupport.requireText(input.body(), "INVALID_BODY", "La réponse est obligatoire.");
		if (body.length() < MIN_BODY_LENGTH) {
			throw ApiException.badRequest("ANSWER_TOO_SHORT",
					"Votre réponse est trop courte (" + MIN_BODY_LENGTH + " caractères minimum).");
		}
		return body;
	}

}
