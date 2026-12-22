package com.novacore.moderation.application;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.AccountModeration;
import com.novacore.identity.AccountStanding;
import com.novacore.identity.Accounts;
import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.moderation.application.ModerationInputs.Decision;
import com.novacore.moderation.application.ModerationInputs.Suspension;
import com.novacore.moderation.application.ModerationViews.CaseDetail;
import com.novacore.moderation.application.ModerationViews.CaseSummary;
import com.novacore.moderation.application.ModerationViews.CurrentContent;
import com.novacore.moderation.application.ModerationViews.DecisionView;
import com.novacore.moderation.application.ModerationViews.PersonView;
import com.novacore.moderation.application.ModerationViews.ReportEntry;
import com.novacore.moderation.application.ModerationViews.UserStandingView;
import com.novacore.moderation.domain.CaseStatus;
import com.novacore.moderation.domain.ContentAction;
import com.novacore.moderation.domain.ModerationCase;
import com.novacore.moderation.domain.ModerationCaseRepository;
import com.novacore.moderation.domain.Report;
import com.novacore.moderation.domain.ReportReason;
import com.novacore.moderation.domain.ReportRepository;
import com.novacore.moderation.domain.ReportRepository.ReasonCount;
import com.novacore.moderation.domain.SuspensionKind;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * File et décisions de modération. Réservé aux modérateurs et administrateurs (vérifié ici, pas
 * seulement sur la route). Toute mesure est motivée et auditée ; une décision et ses effets (retrait,
 * suspension) forment une seule transaction.
 */
@Service
@Transactional
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public class ModerationService {

	private final ModerationCaseRepository cases;

	private final ReportRepository reports;

	private final ReportableContents contents;

	private final AccountModeration accountModeration;

	private final Accounts accounts;

	private final AuditLogger audit;

	private final Clock clock;

	ModerationService(ModerationCaseRepository cases, ReportRepository reports, ReportableContents contents,
			AccountModeration accountModeration, Accounts accounts, AuditLogger audit, Clock clock) {
		this.cases = cases;
		this.reports = reports;
		this.contents = contents;
		this.accountModeration = accountModeration;
		this.accounts = accounts;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Page<CaseSummary> queue(String status, String targetType, Boolean escalated, Pageable pageable) {
		CaseStatus parsedStatus = StringUtils.hasText(status)
				? ReportService.parse(CaseStatus.class, status, "INVALID_STATUS") : null;
		ReportTargetType parsedType = StringUtils.hasText(targetType)
				? ReportService.parse(ReportTargetType.class, targetType, "INVALID_TARGET_TYPE") : null;
		Page<ModerationCase> page = cases.queue(parsedStatus, parsedType, escalated, pageable);
		Map<UUID, ReportReason> dominant = dominantReasons(page.map(ModerationCase::getId).toList());
		People people = new People();
		return page.map(c -> new CaseSummary(c.getId(), c.getTargetType().name(), c.getTargetId(),
				c.getStatus().name(), c.getReportCount(), name(dominant.get(c.getId())), c.getContentTitle(),
				c.getContentExcerpt(), people.get(c.getTargetAuthorId()), c.isEscalated(), c.getFirstReportedAt(),
				c.getLastReportedAt()));
	}

	@Transactional(readOnly = true)
	public CaseDetail detail(UUID caseId) {
		return toDetail(load(caseId));
	}

	public CaseDetail dismiss(UUID caseId, Moderator actor, String note, ClientInfo client) {
		ModerationCase c = loadOpen(caseId);
		checkCanDecide(c, actor);
		String cleanNote = trimToNull(note);
		c.dismiss(actor.id(), cleanNote, clock.instant());
		audit.record(actor.id(), "MODERATION_CASE_DISMISSED", "MODERATION_CASE", caseId, client, cleanNote);
		return toDetail(c);
	}

	public CaseDetail resolve(UUID caseId, Moderator actor, Decision decision, ClientInfo client) {
		ModerationCase c = loadOpen(caseId);
		checkCanDecide(c, actor);
		String note = trimToNull(decision.note());
		if (note == null) {
			throw ApiException.badRequest("NOTE_REQUIRED", "Motivez la décision : elle est communiquée à l'auteur.");
		}
		Instant now = clock.instant();
		Instant suspensionEnd = ModerationRules.suspensionEnd(decision.suspendDays(), decision.suspendPermanently(),
				actor, now);
		if (!decision.removeContent() && !decision.warnAuthor() && suspensionEnd == null) {
			throw ApiException.badRequest("NO_ACTION",
					"Choisissez au moins une mesure, ou classez le dossier sans suite.");
		}
		UUID authorId = c.getTargetAuthorId();
		if ((decision.warnAuthor() || suspensionEnd != null) && authorId == null) {
			throw ApiException.badRequest("NO_AUTHOR", "Ce contenu n'a pas d'auteur identifié à sanctionner.");
		}

		ContentAction contentAction = decision.removeContent() ? removeContent(c, actor, client) : null;
		SuspensionKind suspension = null;
		Instant suspendedUntil = null;
		if (suspensionEnd != null) {
			boolean permanent = suspensionEnd.equals(Instant.MAX);
			suspension = permanent ? SuspensionKind.PERMANENT : SuspensionKind.TEMPORARY;
			suspendedUntil = permanent ? null : suspensionEnd;
			accountModeration.suspend(authorId, actor.id(), actor.admin(), suspendedUntil, note, client);
		}
		else if (decision.warnAuthor()) {
			// En cas de suspension, l'e-mail de suspension porte déjà le motif : pas de second e-mail.
			accountModeration.warn(authorId, actor.id(), warningMessage(c, note), client);
		}

		c.resolve(actor.id(), note, now, contentAction, suspension, suspendedUntil, decision.warnAuthor());
		audit.record(actor.id(), "MODERATION_CASE_RESOLVED", "MODERATION_CASE", caseId, client, note);
		return toDetail(c);
	}

	/** Transmet le dossier à un administrateur (bannissement, cas sensibles) ; lui seul pourra trancher. */
	public CaseDetail escalate(UUID caseId, Moderator actor, ClientInfo client) {
		ModerationCase c = loadOpen(caseId);
		if (!c.isEscalated()) {
			c.escalate();
			audit.record(actor.id(), "MODERATION_CASE_ESCALATED", "MODERATION_CASE", caseId, client);
		}
		return toDetail(c);
	}

	/** Annule un masquage décidé dans ce dossier (erreur de modération, contenu corrigé). */
	public CaseDetail restore(UUID caseId, Moderator actor, ClientInfo client) {
		ModerationCase c = load(caseId);
		if (c.getContentAction() != ContentAction.HIDDEN) {
			throw ApiException.conflict("NOTHING_TO_RESTORE", "Aucun masquage à annuler dans ce dossier.");
		}
		ReportableContent provider = contents.provider(c.getTargetType());
		ContentSnapshot content = provider.find(c.getTargetType(), c.getTargetId())
			.orElseThrow(() -> ApiException.conflict("CONTENT_ALREADY_GONE", "Le contenu n'existe plus."));
		if (content.restorable()) {
			provider.restore(c.getTargetType(), c.getTargetId(), actor.id(), client);
		}
		c.markRestored();
		audit.record(actor.id(), "MODERATION_CONTENT_RESTORED", "MODERATION_CASE", caseId, client);
		return toDetail(c);
	}

	// --- comptes ---

	@Transactional(readOnly = true)
	public UserStandingView standing(UUID userId) {
		AccountStanding standing = accountModeration.standing(userId)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable."));
		return new UserStandingView(standing, cases.countByTargetAuthorIdAndStatus(userId, CaseStatus.RESOLVED));
	}

	/** Suspension directe, hors dossier (par exemple usurpation d'identité signalée autrement). */
	public UserStandingView suspendUser(UUID userId, Moderator actor, Suspension suspension, ClientInfo client) {
		String reason = trimToNull(suspension.reason());
		if (reason == null) {
			throw ApiException.badRequest("NOTE_REQUIRED", "Indiquez le motif de la suspension.");
		}
		Instant end = ModerationRules.suspensionEnd(suspension.days(), suspension.permanent(), actor, clock.instant());
		if (end == null) {
			throw ApiException.badRequest("INVALID_SUSPENSION", "Indiquez une durée ou une suspension définitive.");
		}
		accountModeration.suspend(userId, actor.id(), actor.admin(), end.equals(Instant.MAX) ? null : end, reason,
				client);
		return standing(userId);
	}

	/** Un modérateur lève une suspension temporaire ; un bannissement ne se lève que par un administrateur. */
	public UserStandingView reinstateUser(UUID userId, Moderator actor, ClientInfo client) {
		AccountStanding current = accountModeration.standing(userId)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable."));
		if ("SUSPENDED".equals(current.status()) && current.suspendedUntil() == null && !actor.admin()) {
			throw ApiException.forbidden("PERMANENT_BAN_ADMIN_ONLY",
					"Seul un administrateur peut lever un bannissement définitif.");
		}
		accountModeration.reinstate(userId, actor.id(), client);
		return standing(userId);
	}

	// --- interne ---

	private ContentAction removeContent(ModerationCase c, Moderator actor, ClientInfo client) {
		ReportableContent provider = contents.provider(c.getTargetType());
		ContentSnapshot content = provider.find(c.getTargetType(), c.getTargetId())
			.orElseThrow(() -> ApiException.conflict("CONTENT_ALREADY_GONE", "Le contenu n'existe plus."));
		if (!content.removable()) {
			throw ApiException.conflict("CONTENT_NOT_REMOVABLE",
					"Ce contenu ne peut pas être retiré ; sanctionnez son auteur si nécessaire.");
		}
		RemovalOutcome outcome = provider.remove(c.getTargetType(), c.getTargetId(), actor.id(), client);
		return outcome == RemovalOutcome.DELETED ? ContentAction.DELETED : ContentAction.HIDDEN;
	}

	/** Pas de conflit d'intérêts ; un dossier transmis n'est tranché que par un administrateur. */
	private static void checkCanDecide(ModerationCase c, Moderator actor) {
		if (actor.id().equals(c.getTargetAuthorId())) {
			throw ApiException.forbidden("CONFLICT_OF_INTEREST",
					"Un autre modérateur doit traiter un signalement qui vous concerne.");
		}
		if (c.isEscalated() && !actor.admin()) {
			throw ApiException.forbidden("ESCALATED_TO_ADMIN", "Ce dossier a été transmis à un administrateur.");
		}
	}

	private static String warningMessage(ModerationCase c, String note) {
		String title = c.getContentTitle() != null ? c.getContentTitle() : "(sans titre)";
		return "Contenu concerné : « " + title + " ».\nDécision : " + note;
	}

	private ModerationCase load(UUID caseId) {
		return cases.findById(caseId)
			.orElseThrow(() -> ApiException.notFound("CASE_NOT_FOUND", "Dossier introuvable."));
	}

	private ModerationCase loadOpen(UUID caseId) {
		ModerationCase c = load(caseId);
		if (!c.isOpen()) {
			throw ApiException.conflict("CASE_ALREADY_DECIDED", "Ce dossier a déjà été traité.");
		}
		return c;
	}

	private CaseDetail toDetail(ModerationCase c) {
		List<Report> caseReports = reports.findByCaseIdOrderByCreatedAtAsc(c.getId());
		Map<ReportReason, Long> counts = caseReports.stream()
			.collect(Collectors.groupingBy(Report::getReason, () -> new EnumMap<>(ReportReason.class),
					Collectors.counting()));
		People people = new People();
		List<ReportEntry> entries = caseReports.stream()
			.map(r -> new ReportEntry(r.getId(), people.get(r.getReporterId()), r.getReason().name(), r.getDetails(),
					r.getCreatedAt()))
			.toList();
		CurrentContent current = contents.find(c.getTargetType(), c.getTargetId())
			.map(s -> new CurrentContent(s.title(), s.excerpt(), s.hidden(), s.removable(), s.restorable()))
			.orElse(null);
		UUID authorId = c.getTargetAuthorId();
		AccountStanding standing = authorId != null ? accountModeration.standing(authorId).orElse(null) : null;
		long prior = 0;
		if (authorId != null) {
			prior = cases.countByTargetAuthorIdAndStatus(authorId, CaseStatus.RESOLVED)
					- (c.getStatus() == CaseStatus.RESOLVED ? 1 : 0);
		}
		DecisionView decision = c.getDecidedAt() == null ? null
				: new DecisionView(people.get(c.getDecidedBy()), c.getDecidedAt(), name(c.getContentAction()),
						name(c.getSuspension()), c.getSuspendedUntil(), c.isAuthorWarned(), c.getDecisionNote());
		// Le compteur est tenu par UPDATE atomique : on compte les signalements chargés, toujours à jour.
		return new CaseDetail(c.getId(), c.getTargetType().name(), c.getTargetId(), c.getStatus().name(),
				caseReports.size(), name(ModerationRules.dominantReason(counts)), c.getContentTitle(),
				c.getContentExcerpt(), current, people.get(authorId), standing, prior, c.isEscalated(),
				c.getFirstReportedAt(), caseReports.isEmpty() ? c.getLastReportedAt()
						: caseReports.getLast().getCreatedAt(),
				entries, decision);
	}

	private Map<UUID, ReportReason> dominantReasons(List<UUID> caseIds) {
		if (caseIds.isEmpty()) {
			return Map.of();
		}
		Map<UUID, Map<ReportReason, Long>> byCase = new HashMap<>();
		for (ReasonCount rc : reports.countReasons(caseIds)) {
			byCase.computeIfAbsent(rc.getCaseId(), id -> new EnumMap<>(ReportReason.class))
				.put(rc.getReason(), rc.getTotal());
		}
		Map<UUID, ReportReason> result = new HashMap<>();
		byCase.forEach((id, counts) -> result.put(id, ModerationRules.dominantReason(counts)));
		return result;
	}

	private static String name(Enum<?> value) {
		return value == null ? null : value.name();
	}

	private static String trimToNull(String value) {
		return StringUtils.hasText(value) ? value.strip() : null;
	}

	/** Résout les comptes affichés, avec un cache le temps d'une requête. */
	private final class People {

		private final Map<UUID, PersonView> cache = new HashMap<>();

		PersonView get(UUID id) {
			if (id == null) {
				return null;
			}
			return cache.computeIfAbsent(id, key -> accounts.findById(key)
				.map(a -> new PersonView(a.id(), a.username(), a.displayName()))
				.orElse(new PersonView(key, null, "Compte supprimé")));
		}

	}

}
