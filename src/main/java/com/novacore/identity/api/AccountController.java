package com.novacore.identity.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.identity.api.AuthDtos.ChangePasswordRequest;
import com.novacore.identity.api.AuthDtos.DeletionRequest;
import com.novacore.identity.api.AuthDtos.DeletionResponse;
import com.novacore.identity.api.AuthDtos.DisplayNameRequest;
import com.novacore.identity.api.AuthDtos.EmailChangeRequest;
import com.novacore.identity.api.AuthDtos.MeResponse;
import com.novacore.identity.api.AuthDtos.MessageResponse;
import com.novacore.identity.api.AuthDtos.PasswordConfirmationRequest;
import com.novacore.identity.api.AuthDtos.SessionResponse;
import com.novacore.identity.api.AuthDtos.UsernameRequest;
import com.novacore.identity.application.AccountLifecycleService;
import com.novacore.identity.application.AccountService;
import com.novacore.identity.application.PasswordService;
import com.novacore.identity.domain.UserAccount;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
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

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Mon compte")
class AccountController {

	private final AccountService accounts;

	private final PasswordService passwords;

	private final AccountLifecycleService lifecycle;

	AccountController(AccountService accounts, PasswordService passwords, AccountLifecycleService lifecycle) {
		this.accounts = accounts;
		this.passwords = passwords;
		this.lifecycle = lifecycle;
	}

	@Operation(summary = "Informations du compte connecté")
	@GetMapping
	MeResponse me(@AuthenticationPrincipal Jwt jwt) {
		UserAccount user = accounts.get(CurrentUser.id(jwt));
		return toMe(user);
	}

	@Operation(summary = "Modifier son nom d'affichage")
	@PutMapping
	MeResponse rename(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DisplayNameRequest request,
			HttpServletRequest http) {
		return toMe(lifecycle.rename(CurrentUser.id(jwt), request.displayName(), ClientInfo.from(http)));
	}

	@Operation(summary = "Changer de nom d'utilisateur (une fois tous les 30 jours)")
	@PutMapping("/username")
	MeResponse changeUsername(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UsernameRequest request,
			HttpServletRequest http) {
		return toMe(lifecycle.changeUsername(CurrentUser.id(jwt), request.username(), ClientInfo.from(http)));
	}

	@Operation(summary = "Changer d'adresse e-mail (lien de confirmation envoyé à la nouvelle adresse)")
	@PostMapping("/email")
	@ResponseStatus(HttpStatus.ACCEPTED)
	MessageResponse requestEmailChange(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody EmailChangeRequest request, HttpServletRequest http) {
		lifecycle.requestEmailChange(CurrentUser.id(jwt), request.newEmail(), request.currentPassword(),
				ClientInfo.from(http));
		return new MessageResponse("Si cette adresse est disponible, un lien de confirmation vient d'y être envoyé.");
	}

	@Operation(summary = "Désactiver son compte (se reconnecter le réactive)")
	@PostMapping("/deactivate")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deactivate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordConfirmationRequest request,
			HttpServletRequest http) {
		lifecycle.deactivate(CurrentUser.id(jwt), request.currentPassword(), ClientInfo.from(http));
	}

	@Operation(summary = "Demander la suppression de son compte (effective après 30 jours, annulable en se reconnectant)")
	@PostMapping("/deletion")
	@ResponseStatus(HttpStatus.ACCEPTED)
	DeletionResponse requestDeletion(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DeletionRequest request,
			HttpServletRequest http) {
		Instant deleteAt = lifecycle.requestDeletion(CurrentUser.id(jwt), request.currentPassword(),
				request.confirmation(), ClientInfo.from(http));
		return new DeletionResponse(
				"Votre compte est désactivé et sera supprimé à cette date, sauf si vous vous reconnectez avant.",
				deleteAt);
	}

	@Operation(summary = "Changer son mot de passe (déconnecte les autres appareils)")
	@PutMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request,
			HttpServletRequest http) {
		passwords.change(CurrentUser.id(jwt), CurrentUser.sessionId(jwt), request.currentPassword(),
				request.newPassword(), ClientInfo.from(http));
	}

	@Operation(summary = "Appareils connectés")
	@GetMapping("/sessions")
	List<SessionResponse> sessions(@AuthenticationPrincipal Jwt jwt) {
		UUID current = CurrentUser.sessionId(jwt);
		return accounts.activeSessions(CurrentUser.id(jwt))
			.stream()
			.map(s -> new SessionResponse(s.getId(), s.getUserAgent(), s.getIpAddress(), s.getCreatedAt(),
					s.getLastUsedAt(), s.getExpiresAt(), s.getId().equals(current)))
			.toList();
	}

	@Operation(summary = "Déconnecter un appareil")
	@DeleteMapping("/sessions/{sessionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revokeSession(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sessionId, HttpServletRequest http) {
		accounts.revokeSession(CurrentUser.id(jwt), sessionId, ClientInfo.from(http));
	}


	static MeResponse toMe(UserAccount user) {
		return new MeResponse(user.getId(), user.getEmail(), user.getUsername(), user.getDisplayName(),
				user.getStatus().name(), user.getRoles().stream().map(Enum::name).collect(Collectors.toSet()),
				user.getEmailVerifiedAt(), user.getCreatedAt(), user.getPendingEmail(), user.getUsernameChangedAt());
	}

}
