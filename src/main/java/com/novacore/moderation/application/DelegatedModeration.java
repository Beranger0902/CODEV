package com.novacore.moderation.application;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.ModerationDesk;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportableContent;
import com.novacore.moderation.domain.CaseStatus;
import com.novacore.moderation.domain.ContentAction;
import com.novacore.moderation.domain.ModerationCase;
import com.novacore.moderation.domain.ModerationCaseRepository;
import com.novacore.moderation.domain.ReportReason;
import com.novacore.moderation.domain.ReportRepository;
import com.novacore.moderation.domain.ReportRepository.ReasonCount;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Implémentation de la modération déléguée : retrait ou classement, sans sanction de compte. */
@Service
@Transactional
class DelegatedModeration implements ModerationDesk {

	private final ModerationCaseRepository cases;

	private final ReportRepository reports;

	private final ReportableContents contents;

	private final AuditLogger audit;

	private final Clock clock;

	DelegatedModeration(ModerationCaseRepository cases, ReportRepository reports, ReportableContents contents,
			AuditLogger audit, Clock clock) {
		this.cases = cases;
		this.reports = reports;
		this.contents = contents;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public Page<DeskCase> openCases(UUID scopeId, Pageable pageable) {
		return cases.inScope(scopeId, CaseStatus.OPEN, pageable).map(this::view);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<DeskCase> openCase(UUID caseId) {
		return cases.findById(caseId).filter(ModerationCase::isOpen).map(this::view);
	}

	@Override
	public void resolve(UUID caseId, UUID actorId, boolean removeContent, String note, ClientInfo client) {
		ModerationCase c = loadDelegable(caseId, actorId);
		String cleanNote = requireNote(note);
		ContentAction action = null;
		if (removeContent) {
			ReportableContent provider = contents.provider(c.getTargetType());
			ContentSnapshot content = provider.find(c.getTargetType(), c.getTargetId())
				.orElseThrow(() -> ApiException.conflict("CONTENT_ALREADY_GONE", "Le contenu n'existe plus."));
			if (!content.removable()) {
				throw ApiException.conflict("CONTENT_NOT_REMOVABLE", "Ce contenu ne peut pas être retiré.");
			}
			RemovalOutcome outcome = provider.remove(c.getTargetType(), c.getTargetId(), actorId, client);
			action = outcome == RemovalOutcome.DELETED ? ContentAction.DELETED : ContentAction.HIDDEN;
		}
		else {
			throw ApiException.badRequest("NO_ACTION", "Retirez le contenu, ou classez le dossier sans suite.");
		}
		c.resolve(actorId, cleanNote, clock.instant(), action, null, null, false);
		audit.record(actorId, "MODERATION_CASE_RESOLVED_BY_DELEGATE", "MODERATION_CASE", caseId, client, cleanNote);
	}

	@Override
	public void dismiss(UUID caseId, UUID actorId, String note, ClientInfo client) {
		ModerationCase c = loadDelegable(caseId, actorId);
		String cleanNote = StringUtils.hasText(note) ? note.strip() : null;
		c.dismiss(actorId, cleanNote, clock.instant());
		audit.record(actorId, "MODERATION_CASE_DISMISSED_BY_DELEGATE", "MODERATION_CASE", caseId, client, cleanNote);
	}

	/** Dossier ouvert d'un espace délégué, non transmis à un administrateur, et sans conflit d'intérêts. */
	private ModerationCase loadDelegable(UUID caseId, UUID actorId) {
		ModerationCase c = cases.findById(caseId)
			.filter(x -> x.getScopeId() != null)
			.orElseThrow(() -> ApiException.notFound("CASE_NOT_FOUND", "Dossier introuvable."));
		if (!c.isOpen()) {
			throw ApiException.conflict("CASE_ALREADY_DECIDED", "Ce dossier a déjà été traité.");
		}
		if (c.isEscalated()) {
			throw ApiException.forbidden("ESCALATED_TO_ADMIN", "Ce dossier a été transmis à un administrateur.");
		}
		if (actorId.equals(c.getTargetAuthorId())) {
			throw ApiException.forbidden("CONFLICT_OF_INTEREST", "Un autre responsable doit traiter ce signalement.");
		}
		return c;
	}

	private DeskCase view(ModerationCase c) {
		Map<ReportReason, Long> counts = new EnumMap<>(ReportReason.class);
		for (ReasonCount rc : reports.countReasons(List.of(c.getId()))) {
			counts.put(rc.getReason(), rc.getTotal());
		}
		ReportReason dominant = ModerationRules.dominantReason(counts);
		return new DeskCase(c.getId(), c.getScopeId(), c.getTargetType(), c.getTargetId(), c.getTargetAuthorId(),
				c.getReportCount(), dominant == null ? null : dominant.name(), c.getContentTitle(), c.getContentExcerpt(),
				c.getLastReportedAt(), c.isEscalated());
	}

	private static String requireNote(String note) {
		if (!StringUtils.hasText(note)) {
			throw ApiException.badRequest("NOTE_REQUIRED", "Motivez la décision.");
		}
		return note.strip();
	}

}
