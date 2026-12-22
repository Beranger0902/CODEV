package com.novacore.profile.api;

import java.util.List;
import java.util.UUID;

import com.novacore.profile.api.ProfileDtos.PortfolioItemRequest;
import com.novacore.profile.api.ProfileDtos.PortfolioOrderRequest;
import com.novacore.profile.application.PortfolioService;
import com.novacore.profile.application.ProfileInputs.PortfolioInput;
import com.novacore.profile.application.ProfileViews.PortfolioItemView;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Portfolio de son propre profil. La version publique est incluse dans {@code GET /profiles/{username}}. */
@RestController
@RequestMapping("/api/v1/me/profile/portfolio")
@Tag(name = "Mon profil")
class PortfolioController {

	private final PortfolioService portfolio;

	PortfolioController(PortfolioService portfolio) {
		this.portfolio = portfolio;
	}

	@Operation(summary = "Lister les réalisations de son portfolio")
	@GetMapping
	List<PortfolioItemView> list(@AuthenticationPrincipal Jwt jwt) {
		return portfolio.list(CurrentUser.id(jwt));
	}

	@Operation(summary = "Ajouter une réalisation (éventuellement rattachée à un projet CODEV dont on est membre)")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	PortfolioItemView add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PortfolioItemRequest r) {
		return portfolio.add(CurrentUser.id(jwt), toInput(r));
	}

	@Operation(summary = "Modifier une réalisation")
	@PutMapping("/{itemId}")
	PortfolioItemView update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID itemId,
			@Valid @RequestBody PortfolioItemRequest r) {
		return portfolio.update(CurrentUser.id(jwt), itemId, toInput(r));
	}

	@Operation(summary = "Supprimer une réalisation")
	@DeleteMapping("/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID itemId) {
		portfolio.delete(CurrentUser.id(jwt), itemId);
	}

	@Operation(summary = "Réordonner le portfolio (chaque réalisation citée une fois)")
	@PutMapping("/order")
	List<PortfolioItemView> reorder(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PortfolioOrderRequest r) {
		return portfolio.reorder(CurrentUser.id(jwt), r.itemIds());
	}

	private static PortfolioInput toInput(PortfolioItemRequest r) {
		return new PortfolioInput(r.title(), r.kind(), r.description(), r.role(), r.repoUrl(), r.demoUrl(),
				r.startedOn(), r.endedOn(), r.technologyIds(), r.codevProjectId());
	}

}
