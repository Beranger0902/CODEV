package com.novacore.notification.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.shared.error.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enregistre et sert les notifications internes ; l'historique lu est conservé 180 jours. */
@Service
@Transactional
class NotificationService implements Notifier {

	private static final Duration RETENTION = Duration.ofDays(180);

	private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

	private final NotificationRepository notifications;

	private final Clock clock;

	NotificationService(NotificationRepository notifications, Clock clock) {
		this.notifications = notifications;
		this.clock = clock;
	}

	@Override
	public void notify(Notice notice) {
		if (notice.recipientId() == null || notice.recipientId().equals(notice.actorId())) {
			return;
		}
		notifications.save(new Notification(notice.recipientId(), notice.actorId(), cut(notice.type(), 40),
				cut(notice.title(), 200), cut(notice.message(), 500), cut(notice.link(), 300), clock.instant()));
	}

	@Override
	public void forget(UUID userId) {
		notifications.deleteAllOf(userId);
	}

	@Transactional(readOnly = true)
	Page<NotificationView> list(UUID recipientId, boolean unreadOnly, Pageable pageable) {
		Page<Notification> page = unreadOnly
				? notifications.findByRecipientIdAndReadAtIsNullOrderByCreatedAtDesc(recipientId, pageable)
				: notifications.findByRecipientIdOrderByCreatedAtDesc(recipientId, pageable);
		return page.map(NotificationService::view);
	}

	@Transactional(readOnly = true)
	long unreadCount(UUID recipientId) {
		return notifications.countByRecipientIdAndReadAtIsNull(recipientId);
	}

	NotificationView markRead(UUID id, UUID recipientId) {
		Notification notification = load(id, recipientId);
		notification.markRead(clock.instant());
		return view(notification);
	}

	int markAllRead(UUID recipientId) {
		return notifications.markAllRead(recipientId, clock.instant());
	}

	void delete(UUID id, UUID recipientId) {
		notifications.delete(load(id, recipientId));
	}

	@Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT24H")
	void purge() {
		int purged = notifications.purgeReadBefore(clock.instant().minus(RETENTION));
		if (purged > 0) {
			log.info("{} notification(s) lue(s) de plus de 180 jours purgée(s)", purged);
		}
	}

	private Notification load(UUID id, UUID recipientId) {
		// La notification d'un autre membre est traitée comme introuvable.
		return notifications.findByIdAndRecipientId(id, recipientId)
			.orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "Notification introuvable."));
	}

	private static NotificationView view(Notification n) {
		return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(),
				n.getActorId(), n.getCreatedAt(), n.getReadAt(), n.getReadAt() == null);
	}

	private static String cut(String value, int max) {
		if (value == null) {
			return null;
		}
		return value.length() <= max ? value : value.substring(0, max - 1) + "…";
	}

	record NotificationView(UUID id, String type, String title, String message, String link, UUID actorId,
			Instant createdAt, Instant readAt, boolean unread) {
	}

}
