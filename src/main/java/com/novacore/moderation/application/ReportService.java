package com.novacore.moderation.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.application.ModerationInputs.ReportInput;
import com.novacore.moderation.application.ModerationViews.MyReportView;
import com.novacore.moderation.domain.CaseStatus;
import com.novacore.moderation.domain.ModerationCase;
import com.novacore.moderation.domain.ModerationCaseRepository;
import com.novacore.moderation.domain.Report;
import com.novacore.moderation.domain.ReportReason;
import com.novacore.moderation.domain.ReportRepository;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Signalements des membres : un dossier ouvert par contenu, un signalement par membre et par dossier. */
@Service
@Transactional
public class ReportService {

	private final ModerationCaseRepository cases;

	private final ReportRepository reports;

	private final ReportableContents contents;

	private final Clock clock;

	ReportService(ModerationCaseRepository cases, ReportRepository reports, ReportableContents contents,
			Clock clock) {
		this.cases = cases;
		this.reports = reports;
		this.contents = contents;
		this.clock = clock;
	}

	public MyReportView report(UUID reporterId, ReportInput input) {
		ReportTargetType type = parse(ReportTargetType.class, input.targetType(), "INVALID_TARGET_TYPE");
		ReportReason reason = parse(ReportReason.class, input.reason(), "INVALID_REASON");
		String details = StringUtils.hasText(input.details()) ? input.details().strip() : null;
		ModerationRules.checkDetails(reason, details);
		if (input.targetId() == null) {
			throw ApiException.badRequest("TARGET_NOT_FOUND", "Contenu introuvable.");
		}

		Instant now = clock.instant();
		if (reports.countByReporterIdAndCreatedAtAfter(reporterId, now.minus(Duration.ofDays(1)))
				>= ModerationRules.DAILY_REPORT_LIMIT) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REPORTS",
					"Vous avez atteint la limite de signalements pour aujourd'hui.");
		}
		ContentSnapshot content = contents.find(type, input.targetId())
			.orElseThrow(() -> ApiException.notFound("TARGET_NOT_FOUND", "Contenu introuvable."));
		if (reporterId.equals(content.authorId())) {
			throw ApiException.badRequest("SELF_REPORT", "Vous ne pouvez pas signaler votre propre contenu.");
		}

		ModerationCase moderationCase = cases.findByTargetTypeAndTargetIdAndStatus(type, input.targetId(), CaseStatus.OPEN)
			.orElseGet(() -> cases.saveAndFlush(ModerationCase.open(type, input.targetId(), content.authorId(),
					content.title(), content.excerpt(), content.scopeId(), now)));
		if (reports.existsByCaseIdAndReporterId(moderationCase.getId(), reporterId)) {
			throw ApiException.conflict("ALREADY_REPORTED", "Vous avez déjà signalé ce contenu.");
		}
		Report report = reports.save(new Report(moderationCase.getId(), reporterId, reason, details, now));
		cases.addReport(moderationCase.getId(), now);
		return toView(report, moderationCase);
	}

	@Transactional(readOnly = true)
	public Page<MyReportView> myReports(UUID reporterId, Pageable pageable) {
		Page<Report> page = reports.findByReporterId(reporterId, pageable);
		Map<UUID, ModerationCase> byId = cases.findAllById(page.map(Report::getCaseId).toSet())
			.stream()
			.collect(Collectors.toMap(ModerationCase::getId, Function.identity()));
		return page.map(r -> toView(r, byId.get(r.getCaseId())));
	}

	private static MyReportView toView(Report report, ModerationCase moderationCase) {
		String outcome = switch (moderationCase.getStatus()) {
			case OPEN -> "PENDING";
			case RESOLVED -> "ACTION_TAKEN";
			case DISMISSED -> "NO_VIOLATION";
		};
		return new MyReportView(report.getId(), moderationCase.getTargetType().name(), moderationCase.getTargetId(),
				moderationCase.getContentTitle(), report.getReason().name(), report.getDetails(), report.getCreatedAt(),
				outcome);
	}

	static <E extends Enum<E>> E parse(Class<E> type, String value, String code) {
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw ApiException.badRequest(code, "Valeur invalide : " + value);
		}
	}

}
