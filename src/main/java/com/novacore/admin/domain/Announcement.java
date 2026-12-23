package com.novacore.admin.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Annonce affichée à tous pendant sa période de diffusion ({@code endsAt} nul : sans fin). */
@Entity
@Table(name = "announcements")
public class Announcement {

	@Id
	private UUID id;

	@Column(nullable = false)
	private String title;

	private String body;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private AnnouncementLevel level;

	@Column(nullable = false)
	private Instant startsAt;

	private Instant endsAt;

	@Column(nullable = false)
	private UUID createdBy;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected Announcement() {
	}

	public Announcement(String title, String body, AnnouncementLevel level, Instant startsAt, Instant endsAt,
			UUID createdBy, Instant now) {
		this.id = UUID.randomUUID();
		this.createdBy = createdBy;
		this.createdAt = now;
		update(title, body, level, startsAt, endsAt, now);
	}

	public void update(String title, String body, AnnouncementLevel level, Instant startsAt, Instant endsAt,
			Instant now) {
		this.title = title;
		this.body = body;
		this.level = level;
		this.startsAt = startsAt;
		this.endsAt = endsAt;
		this.updatedAt = now;
	}

	/** Met fin à la diffusion immédiatement. */
	public void end(Instant now) {
		if (endsAt == null || endsAt.isAfter(now)) {
			endsAt = now.isAfter(startsAt) ? now : startsAt.plusSeconds(1);
			updatedAt = now;
		}
	}

	public boolean isActive(Instant now) {
		return !startsAt.isAfter(now) && (endsAt == null || endsAt.isAfter(now));
	}

	public UUID getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public AnnouncementLevel getLevel() {
		return level;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public Instant getEndsAt() {
		return endsAt;
	}

	public UUID getCreatedBy() {
		return createdBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
