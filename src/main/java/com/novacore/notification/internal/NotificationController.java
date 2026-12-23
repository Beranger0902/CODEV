package com.novacore.notification.internal;

import java.util.Map;
import java.util.UUID;

import com.novacore.notification.internal.NotificationService.NotificationView;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Centre de notifications du membre connecté. */
@RestController
@RequestMapping("/api/v1/me/notifications")
@Tag(name = "Notifications")
class NotificationController {

	private final NotificationService notifications;

	NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	@Operation(summary = "Mes notifications, de la plus récente à la plus ancienne (unreadOnly pour les non lues)")
	@GetMapping
	Page<NotificationView> list(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "false") boolean unreadOnly, @PageableDefault(size = 30) Pageable pageable) {
		return notifications.list(CurrentUser.id(jwt), unreadOnly, pageable);
	}

	@Operation(summary = "Nombre de notifications non lues (pastille)")
	@GetMapping("/unread-count")
	Map<String, Long> unreadCount(@AuthenticationPrincipal Jwt jwt) {
		return Map.of("count", notifications.unreadCount(CurrentUser.id(jwt)));
	}

	@Operation(summary = "Marquer une notification comme lue")
	@PostMapping("/{id}/read")
	NotificationView read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return notifications.markRead(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Tout marquer comme lu")
	@PostMapping("/read-all")
	Map<String, Integer> readAll(@AuthenticationPrincipal Jwt jwt) {
		return Map.of("updated", notifications.markAllRead(CurrentUser.id(jwt)));
	}

	@Operation(summary = "Supprimer une notification de son historique")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		notifications.delete(id, CurrentUser.id(jwt));
	}

}
