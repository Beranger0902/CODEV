package com.novacore.moderation.api;

import java.util.UUID;

import com.novacore.moderation.api.ModerationDtos.DecisionRequest;
import com.novacore.moderation.api.ModerationDtos.DismissRequest;
import com.novacore.moderation.api.ModerationDtos.SuspensionRequest;
import com.novacore.moderation.application.ModerationInputs.Decision;
import com.novacore.moderation.application.ModerationInputs.Suspension;
import com.novacore.moderation.application.ModerationService;
import com.novacore.moderation.application.ModerationViews.CaseDetail;
import com.novacore.moderation.application.ModerationViews.CaseSummary;
import com.novacore.moderation.application.ModerationViews.UserStandingView;
import com.novacore.moderation.application.Moderator;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Espace de modération : file des dossiers, décisions et sanctions de comptes (MODERATOR ou ADMIN). */
@RestController
@RequestMapping("/api/v1/moderation")
@Tag(name = "Modération")
class ModerationController {

	private final ModerationService moderation;

	ModerationController(ModerationService moderation) {
		this.moderation = moderation;
	}

	@Operation(summary = "File de modération (par défaut : dossiers ouverts, les plus signalés d'abord)")
	@GetMapping("/cases")
	Page<CaseSummary> queue(@RequestParam(defaultValue = "OPEN") String status,
			@RequestParam(required = false) String targetType, @RequestParam(required = false) Boolean escalated,
			@SortDefault.SortDefaults({ @SortDefault(sort = "reportCount", direction = Sort.Direction.DESC),
					@SortDefault(sort = "lastReportedAt", direction = Sort.Direction.DESC) }) Pageable pageable) {
		return moderation.queue("ALL".equalsIgnoreCase(status) ? null : status, targetType, escalated, pageable);
	}

	@Operation(summary = "Dossier complet : contenu, signalements, auteur et antécédents, décision")
	@GetMapping("/cases/{id}")
	CaseDetail detail(@PathVariable UUID id) {
		return moderation.detail(id);
	}

	@Operation(summary = "Classer sans suite (aucune infraction)")
	@PostMapping("/cases/{id}/dismiss")
	CaseDetail dismiss(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody(required = false) DismissRequest r, HttpServletRequest http) {
		return moderation.dismiss(id, moderator(jwt), r != null ? r.note() : null, ClientInfo.from(http));
	}

	@Operation(summary = "Décider : retrait du contenu, avertissement et/ou suspension de l'auteur (décision motivée)")
	@PostMapping("/cases/{id}/resolve")
	CaseDetail resolve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody DecisionRequest r, HttpServletRequest http) {
		return moderation.resolve(id, moderator(jwt),
				new Decision(isTrue(r.removeContent()), isTrue(r.warnAuthor()), r.suspendDays(),
						isTrue(r.suspendPermanently()), r.note()),
				ClientInfo.from(http));
	}

	@Operation(summary = "Transmettre le dossier à un administrateur")
	@PostMapping("/cases/{id}/escalate")
	CaseDetail escalate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		return moderation.escalate(id, moderator(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Annuler un masquage décidé dans ce dossier")
	@PostMapping("/cases/{id}/restore")
	CaseDetail restore(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		return moderation.restore(id, moderator(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Situation d'un compte (statut, suspension, antécédents)")
	@GetMapping("/users/{userId}")
	UserStandingView standing(@PathVariable UUID userId) {
		return moderation.standing(userId);
	}

	@Operation(summary = "Suspendre un compte (modérateur : 1 à 30 jours ; administrateur : jusqu'à 365 jours ou définitif)")
	@PostMapping("/users/{userId}/suspend")
	UserStandingView suspend(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId,
			@Valid @RequestBody SuspensionRequest r, HttpServletRequest http) {
		return moderation.suspendUser(userId, moderator(jwt), new Suspension(r.days(), isTrue(r.permanent()), r.reason()),
				ClientInfo.from(http));
	}

	@Operation(summary = "Lever une suspension")
	@PostMapping("/users/{userId}/reinstate")
	UserStandingView reinstate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId, HttpServletRequest http) {
		return moderation.reinstateUser(userId, moderator(jwt), ClientInfo.from(http));
	}

	private static boolean isTrue(Boolean value) {
		return Boolean.TRUE.equals(value);
	}

	private static Moderator moderator(Jwt jwt) {
		return new Moderator(CurrentUser.id(jwt), CurrentUser.isAdmin(jwt));
	}

}
