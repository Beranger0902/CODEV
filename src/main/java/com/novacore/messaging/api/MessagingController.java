package com.novacore.messaging.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.novacore.messaging.application.MessagingService;
import com.novacore.messaging.application.MessagingService.BlockedView;
import com.novacore.messaging.application.MessagingService.ConversationState;
import com.novacore.messaging.application.MessagingService.ConversationView;
import com.novacore.messaging.application.MessagingService.MessageInput;
import com.novacore.messaging.application.MessagingService.MessageView;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

/** Messagerie privée du membre connecté. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Messagerie")
class MessagingController {

	private final MessagingService messaging;

	MessagingController(MessagingService messaging) {
		this.messaging = messaging;
	}

	record NewConversationRequest(@NotBlank(message = "Le destinataire est obligatoire.") String recipient,
			@NotBlank(message = "Le message est vide.") @Size(max = 4000) String body, @Size(max = 500) String linkUrl,
			UUID projectId) {
	}

	record MessageRequest(@NotBlank(message = "Le message est vide.") @Size(max = 4000) String body,
			@Size(max = 500) String linkUrl, UUID projectId) {
	}

	@Operation(summary = "Écrire à un membre (nom d'utilisateur) : ouvre la conversation au premier message")
	@PostMapping("/conversations")
	@ResponseStatus(HttpStatus.CREATED)
	MessageView start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NewConversationRequest r) {
		return messaging.sendTo(CurrentUser.id(jwt), r.recipient(),
				new MessageInput(r.body(), r.linkUrl(), r.projectId()));
	}

	@Operation(summary = "Mes conversations (archived = true pour les archivées)")
	@GetMapping("/conversations")
	Page<ConversationView> conversations(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "false") boolean archived, @PageableDefault(size = 30) Pageable pageable) {
		return messaging.conversations(CurrentUser.id(jwt), archived, pageable);
	}

	@Operation(summary = "Messages d'une conversation, du plus récent au plus ancien (before = curseur)")
	@GetMapping("/conversations/{id}/messages")
	List<MessageView> history(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@RequestParam(required = false) Instant before, @RequestParam(defaultValue = "50") int size) {
		return messaging.history(id, CurrentUser.id(jwt), before, size);
	}

	@Operation(summary = "Répondre dans une conversation (lien ou référence de projet facultatifs)")
	@PostMapping("/conversations/{id}/messages")
	@ResponseStatus(HttpStatus.CREATED)
	MessageView reply(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody MessageRequest r) {
		return messaging.reply(id, CurrentUser.id(jwt), new MessageInput(r.body(), r.linkUrl(), r.projectId()));
	}

	@Operation(summary = "Marquer la conversation comme lue")
	@PostMapping("/conversations/{id}/read")
	ConversationState read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return messaging.markRead(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Archiver la conversation (elle ressort au prochain message)")
	@PostMapping("/conversations/{id}/archive")
	ConversationState archive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return messaging.archive(id, CurrentUser.id(jwt), true);
	}

	@Operation(summary = "Désarchiver la conversation")
	@PostMapping("/conversations/{id}/unarchive")
	ConversationState unarchive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return messaging.archive(id, CurrentUser.id(jwt), false);
	}

	@Operation(summary = "Nombre de messages non lus (indicateur)")
	@GetMapping("/me/messages/unread-count")
	Map<String, Long> unread(@AuthenticationPrincipal Jwt jwt) {
		return Map.of("count", messaging.unreadTotal(CurrentUser.id(jwt)));
	}

	@Operation(summary = "Bloquer un membre : plus aucun message dans un sens ni dans l'autre")
	@PutMapping("/users/{username}/block")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void block(@AuthenticationPrincipal Jwt jwt, @PathVariable String username) {
		messaging.block(CurrentUser.id(jwt), username);
	}

	@Operation(summary = "Débloquer un membre")
	@DeleteMapping("/users/{username}/block")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unblock(@AuthenticationPrincipal Jwt jwt, @PathVariable String username) {
		messaging.unblock(CurrentUser.id(jwt), username);
	}

	@Operation(summary = "Membres que j'ai bloqués")
	@GetMapping("/me/blocks")
	List<BlockedView> blocks(@AuthenticationPrincipal Jwt jwt) {
		return messaging.blocked(CurrentUser.id(jwt));
	}

}
