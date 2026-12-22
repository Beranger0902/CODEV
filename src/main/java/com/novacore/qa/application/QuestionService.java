package com.novacore.qa.application;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.novacore.catalog.Catalog;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.qa.application.QaInputs.QuestionInput;
import com.novacore.qa.application.QaViews.CategoryView;
import com.novacore.qa.application.QaViews.QuestionDetail;
import com.novacore.qa.application.QaViews.QuestionSummary;
import com.novacore.qa.domain.AnswerRepository;
import com.novacore.qa.domain.CommentRepository;
import com.novacore.qa.domain.Question;
import com.novacore.qa.domain.QuestionRepository;
import com.novacore.qa.domain.QuestionCategory;
import com.novacore.qa.domain.QuestionStatus;
import com.novacore.qa.domain.Vote;
import com.novacore.qa.domain.VoteRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class QuestionService {

	static final int MAX_TECHNOLOGIES = 5;

	private static final int SIMILAR_LIMIT = 5;

	private final QuestionRepository questions;

	private final AnswerRepository answers;

	private final CommentRepository comments;

	private final VoteRepository votes;

	private final Catalog catalog;

	private final QaAssembler assembler;

	private final AuditLogger audit;

	private final Accounts accounts;

	private final Clock clock;

	QuestionService(QuestionRepository questions, AnswerRepository answers, CommentRepository comments,
			VoteRepository votes, Catalog catalog, QaAssembler assembler, AuditLogger audit, Accounts accounts,
			Clock clock) {
		this.questions = questions;
		this.answers = answers;
		this.comments = comments;
		this.votes = votes;
		this.catalog = catalog;
		this.assembler = assembler;
		this.audit = audit;
		this.accounts = accounts;
		this.clock = clock;
	}

	public QuestionDetail ask(Viewer author, QuestionInput input, ClientInfo client) {
		Question question = Question.ask(author.id(), requireTitle(input), requireBody(input), clock.instant());
		applyContent(question, input);
		questions.saveAndFlush(question);
		audit.record(author.id(), "QUESTION_CREATED", "QUESTION", question.getId(), client);
		return assembler.toDetail(question, List.of(), List.of(), List.of(), author, 0);
	}

	/** Page d'une question. Chaque consultation par un autre que l'auteur compte une vue. */
	public QuestionDetail get(UUID questionId, Viewer viewer) {
		Question question = load(questionId);
		boolean counted = !viewer.is(question.getAuthorId());
		if (counted) {
			questions.incrementViews(questionId);
		}
		return detail(question, viewer, question.getViewCount() + (counted ? 1 : 0));
	}

	@Transactional(readOnly = true)
	public Page<QuestionSummary> search(String status, String category, UUID technologyId, String tag,
			boolean unanswered, String search, Pageable pageable) {
		QuestionStatus parsedStatus = StringUtils.hasText(status)
				? QaSupport.parse(QuestionStatus.class, status, "INVALID_STATUS") : null;
		QuestionCategory parsedCategory = StringUtils.hasText(category)
				? QaSupport.parse(QuestionCategory.class, category, "INVALID_CATEGORY") : null;
		String parsedTag = StringUtils.hasText(tag) ? Tags.normalizeOne(tag) : null;
		String term = StringUtils.hasText(search) ? search.trim() : "";
		var authors = assembler.authors();
		return questions.search(parsedStatus, parsedCategory, technologyId, parsedTag, unanswered, term, pageable)
			.map(q -> assembler.toSummary(q, authors));
	}

	@Transactional(readOnly = true)
	public List<QuestionSummary> similar(UUID questionId) {
		Question question = load(questionId);
		if (question.getTechnologyIds().isEmpty()) {
			return List.of();
		}
		var authors = assembler.authors();
		return questions
			.findSimilar(question.getTechnologyIds(), questionId, PageRequest.of(0, SIMILAR_LIMIT))
			.stream()
			.map(q -> assembler.toSummary(q, authors))
			.toList();
	}

	/** Historique public des questions d'un membre actif. */
	@Transactional(readOnly = true)
	public Page<QuestionSummary> byUsername(String username, Pageable pageable) {
		return byAuthor(activeMember(accounts, username), pageable);
	}

	public static List<CategoryView> categories() {
		return Arrays.stream(QuestionCategory.values()).map(c -> new CategoryView(c.name(), c.label())).toList();
	}

	static UUID activeMember(Accounts accounts, String username) {
		return accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.map(AccountSummary::id)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
	}

	@Transactional(readOnly = true)
	public Page<QuestionSummary> byAuthor(UUID authorId, Pageable pageable) {
		var authors = assembler.authors();
		return questions.findByAuthorId(authorId, pageable).map(q -> assembler.toSummary(q, authors));
	}

	public QuestionDetail update(UUID questionId, Viewer viewer, QuestionInput input, ClientInfo client) {
		Question question = load(questionId);
		if (!question.isAuthor(viewer.id())) {
			throw ApiException.forbidden("NOT_QUESTION_AUTHOR", "Seul l'auteur peut modifier sa question.");
		}
		requireTitle(input);
		requireBody(input);
		applyContent(question, input);
		questions.touch(questionId, clock.instant());
		audit.record(viewer.id(), "QUESTION_UPDATED", "QUESTION", questionId, client);
		return detail(question, viewer, question.getViewCount());
	}

	/** Fermeture par l'auteur ou par un modérateur ; la question reste consultable. */
	public QuestionDetail close(UUID questionId, Viewer viewer, String reason, ClientInfo client) {
		Question question = load(questionId);
		if (!question.isAuthor(viewer.id()) && !viewer.moderator()) {
			throw ApiException.forbidden("NOT_ALLOWED_TO_CLOSE",
					"Seuls l'auteur et les modérateurs peuvent fermer une question.");
		}
		if (question.isClosed()) {
			throw ApiException.conflict("QUESTION_ALREADY_CLOSED", "Cette question est déjà fermée.");
		}
		String cleanReason = QaSupport.trimToNull(reason);
		question.close(viewer.id(), cleanReason);
		audit.record(viewer.id(), "QUESTION_CLOSED", "QUESTION", questionId, client, cleanReason);
		return detail(question, viewer, question.getViewCount());
	}

	/** Un modérateur peut tout rouvrir ; l'auteur seulement ce qu'il a fermé lui-même. */
	public QuestionDetail reopen(UUID questionId, Viewer viewer, ClientInfo client) {
		Question question = load(questionId);
		if (!question.isClosed()) {
			throw ApiException.conflict("QUESTION_NOT_CLOSED", "Cette question n'est pas fermée.");
		}
		boolean closedByAuthor = question.isAuthor(viewer.id()) && viewer.is(question.getClosedBy());
		if (!viewer.moderator() && !closedByAuthor) {
			throw ApiException.forbidden("NOT_ALLOWED_TO_REOPEN",
					"Seul un modérateur peut rouvrir une question qu'il a fermée.");
		}
		question.reopen();
		audit.record(viewer.id(), "QUESTION_REOPENED", "QUESTION", questionId, client);
		return detail(question, viewer, question.getViewCount());
	}

	/**
	 * L'auteur peut supprimer sa question tant qu'elle n'a pas de réponse (les réponses des autres
	 * restent utiles à la communauté) ; un modérateur peut toujours la supprimer.
	 */
	public void delete(UUID questionId, Viewer viewer, ClientInfo client) {
		Question question = load(questionId);
		if (!viewer.moderator()) {
			if (!question.isAuthor(viewer.id())) {
				throw ApiException.forbidden("NOT_QUESTION_AUTHOR", "Seul l'auteur peut supprimer sa question.");
			}
			if (question.getAnswerCount() > 0) {
				throw ApiException.conflict("QUESTION_HAS_ANSWERS",
						"Une question qui a reçu des réponses ne peut plus être supprimée. Vous pouvez la fermer.");
			}
		}
		if (question.getAcceptedAnswerId() != null) {
			// Lève la référence croisée question → réponse avant la suppression en cascade.
			question.clearAcceptedAnswer();
			questions.flush();
		}
		questions.delete(question);
		audit.record(viewer.id(), "QUESTION_DELETED", "QUESTION", questionId, client);
	}

	// --- helpers partagés avec les autres services du module ---

	Question load(UUID questionId) {
		return questions.findById(questionId)
			.orElseThrow(() -> ApiException.notFound("QUESTION_NOT_FOUND", "Question introuvable."));
	}

	QuestionDetail detail(Question question, Viewer viewer, long viewCount) {
		List<Vote> viewerVotes = viewer.isAuthenticated()
				? votes.findByQuestionIdAndVoterId(question.getId(), viewer.id()) : List.of();
		return assembler.toDetail(question, answers.findByQuestionId(question.getId()),
				comments.findByQuestionIdOrderByCreatedAtAsc(question.getId()), viewerVotes, viewer, viewCount);
	}

	private void applyContent(Question question, QuestionInput input) {
		question.updateContent(input.title().trim(), input.body().trim(), QaSupport.blockOrNull(input.codeSnippet()),
				QaSupport.blockOrNull(input.errorMessage()), QaSupport.trimToNull(input.expectedResult()),
				QaSupport.trimToNull(input.attempts()));
		List<UUID> technologyIds = input.technologyIds() == null ? List.of()
				: input.technologyIds().stream().distinct().toList();
		if (technologyIds.isEmpty()) {
			throw ApiException.badRequest("TECHNOLOGY_REQUIRED", "Indiquez au moins une technologie.");
		}
		if (technologyIds.size() > MAX_TECHNOLOGIES) {
			throw ApiException.badRequest("TOO_MANY_TECHNOLOGIES",
					"Pas plus de " + MAX_TECHNOLOGIES + " technologies par question.");
		}
		if (catalog.existingTechnologyIds(technologyIds).size() != technologyIds.size()) {
			throw ApiException.badRequest("UNKNOWN_TECHNOLOGY", "Une ou plusieurs technologies sont inconnues.");
		}
		question.replaceTechnologies(technologyIds);
		question.replaceTags(Tags.normalize(input.tags()));
		question.categorize(StringUtils.hasText(input.category())
				? QaSupport.parse(QuestionCategory.class, input.category(), "INVALID_CATEGORY")
				: QuestionCategory.OTHER);
	}

	private static String requireTitle(QuestionInput input) {
		return QaSupport.requireText(input.title(), "INVALID_TITLE", "Le titre est obligatoire.");
	}

	private static String requireBody(QuestionInput input) {
		return QaSupport.requireText(input.body(), "INVALID_BODY", "La description est obligatoire.");
	}

}
