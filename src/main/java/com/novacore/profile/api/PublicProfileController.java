package com.novacore.profile.api;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.novacore.profile.application.AvatarService;
import com.novacore.profile.application.ProfileSearchService;
import com.novacore.profile.application.ProfileSearchService.ProfileCard;
import com.novacore.profile.application.ProfileSearchService.ProfileQuery;
import com.novacore.profile.application.ProfileService;
import com.novacore.profile.application.ProfileViews.ProfileDetail;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.storage.MediaStorage.StoredFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Profil public par nom d'utilisateur. Accessible sans connexion ; la visibilité du profil
 * décide de ce qui est renvoyé (le jeton, optionnel, identifie le spectateur).
 */
@RestController
@RequestMapping("/api/v1/profiles")
@Tag(name = "Profils publics")
@SecurityRequirements
class PublicProfileController {

	private final ProfileService profiles;

	private final AvatarService avatars;

	private final ProfileSearchService search;

	private final Clock clock;

	PublicProfileController(ProfileService profiles, AvatarService avatars, ProfileSearchService search, Clock clock) {
		this.profiles = profiles;
		this.avatars = avatars;
		this.search = search;
		this.clock = clock;
	}

	@Operation(summary = "Rechercher des profils par compétences, disponibilité, niveau, pays ou texte",
			description = "`skill` (répétable) : le profil doit avoir toutes ces compétences, au niveau `minLevel` "
					+ "ou au-dessus. `availability` (répétable ou séparée par des virgules) : l'une de ces disponibilités. "
					+ "Les profils privés n'apparaissent jamais ; ceux réservés aux membres, seulement une fois connecté.")
	@GetMapping
	Page<ProfileCard> search(@RequestParam(name = "skill", required = false) List<UUID> skills,
			@RequestParam(required = false) String minLevel,
			@RequestParam(name = "availability", required = false) List<String> availabilities,
			@RequestParam(required = false) String experienceLevel, @RequestParam(required = false) String country,
			@RequestParam(defaultValue = "false") boolean mentoring, @RequestParam(required = false) UUID domainId,
			@RequestParam(required = false) String search, @PageableDefault(size = 20) Pageable pageable,
			@AuthenticationPrincipal @Nullable Jwt jwt) {
		return this.search.search(new ProfileQuery(skills, minLevel, availabilities, experienceLevel, country, mentoring,
				domainId, search), jwt != null ? CurrentUser.id(jwt) : null, pageable);
	}

	@Operation(summary = "Consulter le profil public d'un membre")
	@GetMapping("/{username}")
	ProfileDetail profile(@PathVariable String username, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return profiles.getPublic(username, jwt != null ? CurrentUser.id(jwt) : null);
	}


	@Operation(summary = "Photo d'un membre (mêmes règles de visibilité que son profil)")
	@GetMapping("/{username}/avatar")
	ResponseEntity<byte[]> avatar(@PathVariable String username, @AuthenticationPrincipal @Nullable Jwt jwt) {
		StoredFile file = avatars.get(username, jwt != null ? CurrentUser.id(jwt) : null);
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(file.contentType()))
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
			.body(file.content());
	}

	@Operation(summary = "Version imprimable du profil (HTML, à imprimer ou enregistrer en PDF)")
	@GetMapping(path = "/{username}/print", produces = MediaType.TEXT_HTML_VALUE)
	ResponseEntity<String> print(@PathVariable String username, @AuthenticationPrincipal @Nullable Jwt jwt) {
		ProfileDetail profile = profiles.getPublic(username, jwt != null ? CurrentUser.id(jwt) : null);
		return ResponseEntity.ok()
			// Aucun script : seuls les styles de la page et les images du site sont autorisés.
			.header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'")
			.contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
			.body(ProfilePrintPage.render(profile, LocalDate.now(clock)));
	}

}
