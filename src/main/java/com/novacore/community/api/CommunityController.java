package com.novacore.community.api;

import java.util.List;
import java.util.UUID;

import com.novacore.community.application.CommunityService;
import com.novacore.community.application.CommunityService.CommunityInput;
import com.novacore.community.application.CommunityViews.CommunityDetail;
import com.novacore.community.application.CommunityViews.CommunitySummary;
import com.novacore.community.application.CommunityViews.InvitationView;
import com.novacore.community.application.CommunityViews.MemberView;
import com.novacore.community.application.CommunitySupport;
import com.novacore.community.application.MembershipService;
import com.novacore.moderation.ModerationDesk.DeskCase;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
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

/** Communautés : répertoire, page, adhésion, membres, invitations et signalements (lecture publique). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Communautés")
class CommunityController {

	private final CommunityService communities;

	private final MembershipService memberships;

	private final CommunitySupport support;

	CommunityController(CommunityService communities, MembershipService memberships, CommunitySupport support) {
		this.communities = communities;
		this.memberships = memberships;
		this.support = support;
	}

	record CommunityRequest(
			@NotBlank(message = "Le nom est obligatoire.") @Size(min = 3, max = 100) String name,
			@Size(max = 2000) String description, @Size(max = 5000) String rules, String kind, UUID parentId,
			@Size(max = 2) String countryCode, @Size(max = 80) String city, @Size(max = 150) String institution,
			String joinPolicy, String visibility, @Size(max = 10) List<UUID> technologyIds,
			@Size(max = 5) List<UUID> domainIds) {
	}

	record RoleRequest(@NotBlank(message = "Le rôle est obligatoire.") String role) {
	}

	record OwnershipRequest(@NotNull(message = "Le nouveau responsable est obligatoire.") UUID newOwnerId) {
	}

	record InviteRequest(@NotBlank(message = "Le nom d'utilisateur est obligatoire.") String username) {
	}

	record DecisionRequest(Boolean removeContent, @Size(max = 1000) String note) {
	}

	@Operation(summary = "Répertoire des communautés (kind, technologyId, domainId, country, parentId, search)")
	@GetMapping("/communities")
	Page<CommunitySummary> directory(@AuthenticationPrincipal @Nullable Jwt jwt,
			@RequestParam(required = false) String kind, @RequestParam(required = false) UUID technologyId,
			@RequestParam(required = false) UUID domainId, @RequestParam(required = false) String country,
			@RequestParam(required = false) UUID parentId, @RequestParam(required = false) String search,
			@PageableDefault(size = 20, sort = "memberCount", direction = Sort.Direction.DESC) Pageable pageable) {
		return communities.directory(kind, technologyId, domainId, country, parentId, search, viewer(jwt), pageable);
	}

	@Operation(summary = "Créer une communauté (le créateur en devient responsable)")
	@PostMapping("/communities")
	@ResponseStatus(HttpStatus.CREATED)
	CommunityDetail create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CommunityRequest r,
			HttpServletRequest http) {
		return communities.create(CurrentUser.id(jwt), toInput(r), ClientInfo.from(http));
	}

	@Operation(summary = "Page d'une communauté : description, règles, responsables, chapitres, procédure de signalement")
	@GetMapping("/communities/{slug}")
	CommunityDetail detail(@PathVariable String slug, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return communities.detail(slug, viewer(jwt));
	}

	@Operation(summary = "Modifier la communauté (responsables)")
	@PutMapping("/communities/{slug}")
	CommunityDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug,
			@Valid @RequestBody CommunityRequest r, HttpServletRequest http) {
		return communities.update(slug, CurrentUser.id(jwt), toInput(r), ClientInfo.from(http));
	}

	@Operation(summary = "Supprimer la communauté (responsable)")
	@DeleteMapping("/communities/{slug}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, HttpServletRequest http) {
		communities.delete(slug, CurrentUser.id(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Mes communautés")
	@GetMapping("/me/communities")
	List<CommunitySummary> mine(@AuthenticationPrincipal Jwt jwt) {
		return communities.mine(CurrentUser.id(jwt));
	}

	@Operation(summary = "Rejoindre (immédiat, sur validation, ou en acceptant une invitation)")
	@PostMapping("/communities/{slug}/join")
	MemberView join(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug) {
		return memberships.join(slug, CurrentUser.id(jwt));
	}

	@Operation(summary = "Quitter la communauté")
	@PostMapping("/communities/{slug}/leave")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void leave(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug) {
		memberships.leave(slug, CurrentUser.id(jwt));
	}

	@Operation(summary = "Membres (status = ACTIVE ; PENDING et BANNED pour les responsables)")
	@GetMapping("/communities/{slug}/members")
	Page<MemberView> members(@PathVariable String slug, @AuthenticationPrincipal @Nullable Jwt jwt,
			@RequestParam(required = false) String status, @PageableDefault(size = 50) Pageable pageable) {
		return memberships.members(slug, viewer(jwt), status, pageable);
	}

	@Operation(summary = "Accepter une demande d'adhésion")
	@PostMapping("/communities/{slug}/members/{userId}/approve")
	MemberView approve(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID userId,
			HttpServletRequest http) {
		return memberships.approve(slug, CurrentUser.id(jwt), userId, ClientInfo.from(http));
	}

	@Operation(summary = "Refuser une demande d'adhésion")
	@PostMapping("/communities/{slug}/members/{userId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reject(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID userId,
			HttpServletRequest http) {
		memberships.reject(slug, CurrentUser.id(jwt), userId, ClientInfo.from(http));
	}

	@Operation(summary = "Nommer modérateur ou repasser membre (responsable)")
	@PutMapping("/communities/{slug}/members/{userId}/role")
	MemberView role(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID userId,
			@Valid @RequestBody RoleRequest r, HttpServletRequest http) {
		return memberships.changeRole(slug, CurrentUser.id(jwt), userId, r.role(), ClientInfo.from(http));
	}

	@Operation(summary = "Retirer un membre (ban = true pour l'exclure durablement)")
	@DeleteMapping("/communities/{slug}/members/{userId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID userId,
			@RequestParam(defaultValue = "false") boolean ban, HttpServletRequest http) {
		memberships.remove(slug, CurrentUser.id(jwt), userId, ban, ClientInfo.from(http));
	}

	@Operation(summary = "Lever une exclusion")
	@PostMapping("/communities/{slug}/members/{userId}/unban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unban(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID userId,
			HttpServletRequest http) {
		memberships.unban(slug, CurrentUser.id(jwt), userId, ClientInfo.from(http));
	}

	@Operation(summary = "Transmettre la responsabilité de la communauté")
	@PostMapping("/communities/{slug}/ownership")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void transfer(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug,
			@Valid @RequestBody OwnershipRequest r, HttpServletRequest http) {
		memberships.transferOwnership(slug, CurrentUser.id(jwt), r.newOwnerId(), ClientInfo.from(http));
	}

	@Operation(summary = "Inviter un membre (nom d'utilisateur)")
	@PostMapping("/communities/{slug}/invitations")
	@ResponseStatus(HttpStatus.CREATED)
	InvitationView invite(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug,
			@Valid @RequestBody InviteRequest r) {
		return memberships.invite(slug, CurrentUser.id(jwt), r.username());
	}

	@Operation(summary = "Invitations en attente de la communauté (responsables)")
	@GetMapping("/communities/{slug}/invitations")
	List<InvitationView> invitations(@AuthenticationPrincipal @Nullable Jwt jwt, @PathVariable String slug) {
		return memberships.pendingInvitations(slug, user(jwt));
	}

	@Operation(summary = "Mes invitations à rejoindre des communautés")
	@GetMapping("/me/community-invitations")
	List<InvitationView> myInvitations(@AuthenticationPrincipal Jwt jwt) {
		return memberships.myInvitations(CurrentUser.id(jwt));
	}

	@Operation(summary = "Accepter une invitation")
	@PostMapping("/community-invitations/{id}/accept")
	MemberView accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return memberships.acceptInvitation(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Décliner une invitation")
	@PostMapping("/community-invitations/{id}/decline")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		memberships.declineInvitation(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Révoquer une invitation (son auteur ou un responsable)")
	@DeleteMapping("/community-invitations/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		memberships.revokeInvitation(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Signalements en cours dans la communauté (responsables)")
	@GetMapping("/communities/{slug}/reports")
	Page<DeskCase> reports(@AuthenticationPrincipal @Nullable Jwt jwt, @PathVariable String slug,
			@PageableDefault(size = 20) Pageable pageable) {
		return support.reports(slug, user(jwt), pageable);
	}

	@Operation(summary = "Traiter un signalement : retirer le contenu (décision motivée)")
	@PostMapping("/communities/{slug}/reports/{caseId}/resolve")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void resolve(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID caseId,
			@Valid @RequestBody DecisionRequest r, HttpServletRequest http) {
		support.resolveReport(slug, CurrentUser.id(jwt), caseId, Boolean.TRUE.equals(r.removeContent()), r.note(),
				ClientInfo.from(http));
	}

	@Operation(summary = "Classer un signalement sans suite")
	@PostMapping("/communities/{slug}/reports/{caseId}/dismiss")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void dismiss(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @PathVariable UUID caseId,
			@Valid @RequestBody(required = false) DecisionRequest r, HttpServletRequest http) {
		support.dismissReport(slug, CurrentUser.id(jwt), caseId, r != null ? r.note() : null, ClientInfo.from(http));
	}

	private static CommunityInput toInput(CommunityRequest r) {
		return new CommunityInput(r.name(), r.description(), r.rules(), r.kind(), r.parentId(), r.countryCode(),
				r.city(), r.institution(), r.joinPolicy(), r.visibility(), r.technologyIds(), r.domainIds());
	}

	/** Route GET couverte par la règle publique « /communities/** » mais réservée aux responsables. */
	private static UUID user(@Nullable Jwt jwt) {
		if (jwt == null) {
			throw ApiException.unauthorized("AUTH_REQUIRED", "Connectez-vous pour accéder à cette page.");
		}
		return CurrentUser.id(jwt);
	}

	static UUID viewer(@Nullable Jwt jwt) {
		return jwt == null ? null : CurrentUser.id(jwt);
	}

}
