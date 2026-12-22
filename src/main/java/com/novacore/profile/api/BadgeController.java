package com.novacore.profile.api;

import java.util.List;

import com.novacore.profile.application.BadgeCatalog;
import com.novacore.profile.application.ProfileViews.BadgeView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Critères publics d'attribution des badges communautaires. */
@RestController
@RequestMapping("/api/v1/badges")
@Tag(name = "Profils publics")
@SecurityRequirements
class BadgeController {

	@Operation(summary = "Liste des badges et de leurs critères")
	@GetMapping
	List<BadgeView> badges() {
		return BadgeCatalog.all();
	}

}
