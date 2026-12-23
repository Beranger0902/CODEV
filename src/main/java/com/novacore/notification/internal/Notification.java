package com.novacore.notification.internal;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
class Notification {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID recipientId;

	@Column(updatable = false)
	private UUID actorId;

	@Column(nullable = false, updatable = false)
	private String type;

	@Column(nullable = false, updatable = false)
	private String title;

	@Column(updatable = false)
	private String message;

	@Column(updatable = false)
	private String link;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant readAt;

	protected Notification() {
	}

	Notification(UUID recipientId, UUID actorId, String type, String title, String message, String link,
			Instant now) {
		this.id = UUID.randomUUID();
		this.recipientId = recipientId;
		this.actorId = actorId;
		this.type = type;
		this.title = title;
		this.message = message;
		this.link = link;
		this.createdAt = now;
	}

	void markRead(Instant now) {
		if (readAt == null) {
			readAt = now;
		}
	}

	UUID getId() {
		return id;
	}

	UUID getRecipientId() {
		return recipientId;
	}

	UUID getActorId() {
		return actorId;
	}

	String getType() {
		return type;
	}

	String getTitle() {
		return title;
	}

	String getMessage() {
		return message;
	}

	String getLink() {
		return link;
	}

	Instant getCreatedAt() {
		return createdAt;
	}

	Instant getReadAt() {
		return readAt;
	}

}
