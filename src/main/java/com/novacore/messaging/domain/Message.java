package com.novacore.messaging.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Message d'une conversation, avec un lien ou une référence de projet facultatifs. */
@Entity
@Table(name = "messages")
public class Message {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID conversationId;

	@Column(nullable = false, updatable = false)
	private UUID senderId;

	@Column(nullable = false, updatable = false)
	private String body;

	@Column(updatable = false)
	private String linkUrl;

	@Column(updatable = false)
	private UUID projectId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private boolean removedByModeration;

	protected Message() {
	}

	public Message(UUID conversationId, UUID senderId, String body, String linkUrl, UUID projectId, Instant now) {
		this.id = UUID.randomUUID();
		this.conversationId = conversationId;
		this.senderId = senderId;
		this.body = body;
		this.linkUrl = linkUrl;
		this.projectId = projectId;
		this.createdAt = now;
	}

	public void removeByModeration() {
		removedByModeration = true;
	}

	public UUID getId() {
		return id;
	}

	public UUID getConversationId() {
		return conversationId;
	}

	public UUID getSenderId() {
		return senderId;
	}

	public String getBody() {
		return body;
	}

	public String getLinkUrl() {
		return linkUrl;
	}

	public UUID getProjectId() {
		return projectId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public boolean isRemovedByModeration() {
		return removedByModeration;
	}

}
