package com.novacore.feed.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Image téléversée avant publication ; rattachée à un post, ou purgée si elle reste orpheline. */
@Entity
@Table(name = "feed_post_images")
public class PostImage {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID uploaderId;

	private UUID postId;

	@Column(nullable = false, updatable = false)
	private String storageKey;

	@Column(nullable = false)
	private int position;

	@Column(nullable = false, updatable = false)
	private int width;

	@Column(nullable = false, updatable = false)
	private int height;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected PostImage() {
	}

	public PostImage(UUID uploaderId, String storageKey, int width, int height, Instant now) {
		this.id = UUID.randomUUID();
		this.uploaderId = uploaderId;
		this.storageKey = storageKey;
		this.width = width;
		this.height = height;
		this.createdAt = now;
	}

	public void attachTo(UUID postId, int position) {
		this.postId = postId;
		this.position = position;
	}

	public void detach() {
		this.postId = null;
		this.position = 0;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUploaderId() {
		return uploaderId;
	}

	public UUID getPostId() {
		return postId;
	}

	public String getStorageKey() {
		return storageKey;
	}

	public int getPosition() {
		return position;
	}

	public int getWidth() {
		return width;
	}

	public int getHeight() {
		return height;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
