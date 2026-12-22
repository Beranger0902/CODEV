package com.novacore.moderation.api;

import com.novacore.moderation.api.ModerationDtos.ReportRequest;
import com.novacore.moderation.application.ModerationInputs.ReportInput;
import com.novacore.moderation.application.ModerationViews.MyReportView;
import com.novacore.moderation.application.ReportService;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Signalements des membres connectés. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Signalements")
class ReportController {

	private final ReportService reports;

	ReportController(ReportService reports) {
		this.reports = reports;
	}

	@Operation(summary = "Signaler un contenu (QUESTION, ANSWER, QA_COMMENT, PROJECT, PROFILE)")
	@PostMapping("/reports")
	@ResponseStatus(HttpStatus.CREATED)
	MyReportView report(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ReportRequest r) {
		return reports.report(CurrentUser.id(jwt), new ReportInput(r.targetType(), r.targetId(), r.reason(), r.details()));
	}

	@Operation(summary = "Mes signalements et leur issue")
	@GetMapping("/me/reports")
	Page<MyReportView> myReports(@AuthenticationPrincipal Jwt jwt,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return reports.myReports(CurrentUser.id(jwt), pageable);
	}

}
