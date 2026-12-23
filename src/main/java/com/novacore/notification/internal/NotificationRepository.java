package com.novacore.notification.internal;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface NotificationRepository extends JpaRepository<Notification, UUID> {

	Page<Notification> findByRecipientIdOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

	Page<Notification> findByRecipientIdAndReadAtIsNullOrderByCreatedAtDesc(UUID recipientId, Pageable pageable);

	long countByRecipientIdAndReadAtIsNull(UUID recipientId);

	Optional<Notification> findByIdAndRecipientId(UUID id, UUID recipientId);

	@Modifying
	@Query("update Notification n set n.readAt = :now where n.recipientId = :recipientId and n.readAt is null")
	int markAllRead(UUID recipientId, Instant now);

	@Modifying
	@Query("delete from Notification n where n.recipientId = :userId or n.actorId = :userId")
	int deleteAllOf(UUID userId);

	/** Historique borné : les notifications lues anciennes sont purgées. */
	@Modifying
	@Query("delete from Notification n where n.readAt is not null and n.createdAt < :before")
	int purgeReadBefore(Instant before);

}
