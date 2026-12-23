package com.novacore.search.api;

import java.util.List;
import java.util.Set;

import com.novacore.search.application.SearchService;
import com.novacore.search.application.SearchService.SearchResponse;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@Tag(name = "Recherche")
@SecurityRequirements
class SearchController {

	private final SearchService search;

	SearchController(SearchService search) {
		this.search = search;
	}

	@Operation(summary = "Recherche générale (profils, projets, questions, communautés, technologies)",
			description = "Résultats regroupés par type ; `type` (répétable) restreint les groupes, "
					+ "`limit` fixe le nombre de résultats par groupe (20 au plus).")
	@GetMapping
	SearchResponse search(@RequestParam String q, @RequestParam(name = "type", required = false) Set<String> types,
			@RequestParam(defaultValue = "5") int limit, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return search.search(q, types, jwt != null ? CurrentUser.id(jwt) : null, limit);
	}

	@Operation(summary = "Suggestions de mots-clés pendant la saisie (2 caractères au moins)")
	@GetMapping("/suggestions")
	List<String> suggestions(@RequestParam String q, @RequestParam(defaultValue = "10") int limit) {
		return search.suggest(q, limit);
	}

}
