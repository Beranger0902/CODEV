package com.novacore.admin.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.admin.application.AnnouncementService;
import com.novacore.admin.application.AnnouncementService.AnnouncementInput;
import com.novacore.admin.application.AnnouncementService.AnnouncementView;
import com.novacore.admin.application.AdminDashboardService;
import com.novacore.admin.application.AdminDashboardService.Dashboard;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Administration — tableau de bord et annonces")
class AdminController {

	private final AdminDashboardService dashboard;

	private final AnnouncementService announcements;

	AdminController(AdminDashboardService dashboard, AnnouncementService announcements) {
		this.dashboard = dashboard;
		this.announcements = announcements;
	}

	@Operation(summary = "Tableau de bord : alertes et indicateurs par rubrique (ADMIN)",
			description = "`days` : période des indicateurs « sur la période » (1 à 365, 7 par défaut).")
	@GetMapping("/admin/dashboard")
	Dashboard dashboard(@RequestParam(defaultValue = "7") int days) {
		return dashboard.dashboard(days);
	}

	@Operation(summary = "Toutes les annonces, y compris passées et programmées (ADMIN)")
	@GetMapping("/admin/announcements")
	Page<AnnouncementView> all(@PageableDefault(size = 20) Pageable pageable) {
		return announcements.all(pageable);
	}

	@Operation(summary = "Publier une annonce (ADMIN) ; sans début, elle est diffusée immédiatement")
	@PostMapping("/admin/announcements")
	@ResponseStatus(HttpStatus.CREATED)
	AnnouncementView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AnnouncementRequest r,
			HttpServletRequest http) {
		return announcements.create(CurrentUser.id(jwt), r.toInput(), ClientInfo.from(http));
	}

	@Operation(summary = "Modifier une annonce (ADMIN)")
	@PutMapping("/admin/announcements/{id}")
	AnnouncementView update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody AnnouncementRequest r, HttpServletRequest http) {
		return announcements.update(id, CurrentUser.id(jwt), r.toInput(), ClientInfo.from(http));
	}

	@Operation(summary = "Mettre fin à la diffusion d'une annonce (ADMIN)")
	@PostMapping("/admin/announcements/{id}/end")
	AnnouncementView end(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		return announcements.end(id, CurrentUser.id(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Supprimer une annonce (ADMIN)")
	@DeleteMapping("/admin/announcements/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		announcements.delete(id, CurrentUser.id(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Annonces en cours de diffusion (public)")
	@SecurityRequirements
	@GetMapping("/announcements")
	List<AnnouncementView> active() {
		return announcements.active();
	}

	record AnnouncementRequest(@NotBlank(message = "Le titre est obligatoire.") @Size(max = 150) String title,
			@Size(max = 2000) String body, String level, Instant startsAt, Instant endsAt) {

		AnnouncementInput toInput() {
			return new AnnouncementInput(title, body, level, startsAt, endsAt);
		}

	}

}
