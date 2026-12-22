package com.novacore.identity.api;

import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.api.AuthDtos.AdminUserResponse;
import com.novacore.identity.api.AuthDtos.RolesRequest;
import com.novacore.identity.application.AdminUserService;
import com.novacore.identity.domain.UserAccount;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Administration des comptes (ADMIN) : recherche et rôles globaux. Les suspensions passent par la modération. */
@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Administration des comptes")
class AdminUserController {

	private final AdminUserService admin;

	AdminUserController(AdminUserService admin) {
		this.admin = admin;
	}

	@Operation(summary = "Rechercher des comptes (texte sur e-mail, nom d'utilisateur ou nom affiché ; statut ; rôle)")
	@GetMapping
	Page<AdminUserResponse> search(@RequestParam(required = false) String search,
			@RequestParam(required = false) String status, @RequestParam(required = false) String role,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return admin.search(status, role, search, pageable).map(AdminUserController::toResponse);
	}

	@Operation(summary = "Détail d'un compte")
	@GetMapping("/{userId}")
	AdminUserResponse get(@PathVariable UUID userId) {
		return toResponse(admin.get(userId));
	}

	@Operation(summary = "Remplacer les rôles globaux (MODERATOR, ADMIN ; MEMBER est implicite)")
	@PutMapping("/{userId}/roles")
	AdminUserResponse replaceRoles(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID userId,
			@Valid @RequestBody RolesRequest request, HttpServletRequest http) {
		return toResponse(admin.replaceRoles(userId, CurrentUser.id(jwt), request.roles(), ClientInfo.from(http)));
	}

	private static AdminUserResponse toResponse(UserAccount user) {
		return new AdminUserResponse(user.getId(), user.getEmail(), user.getUsername(), user.getDisplayName(),
				user.getStatus().name(), user.getRoles().stream().map(Enum::name).collect(Collectors.toSet()),
				user.getEmailVerifiedAt(), user.getCreatedAt(), user.getSuspendedUntil(), user.getSuspensionReason(),
				user.getDeactivatedAt(), user.getDeletionScheduledAt());
	}

}
