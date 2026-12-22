package com.novacore.moderation.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Signalement d'un membre, rattaché au dossier ouvert du contenu visé. Immuable. */
@Entity
@Table(name = "moderation_reports")
public class Report {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID caseId;

	@Column(nullable = false, updatable = false)
	private UUID reporterId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private ReportReason reason;

	@Column(updatable = false)
	private String details;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected Report() {
	}

	public Report(UUID caseId, UUID reporterId, ReportReason reason, String details, Instant now) {
		this.id = UUID.randomUUID();
		this.caseId = caseId;
		this.reporterId = reporterId;
		this.reason = reason;
		this.details = details;
		this.createdAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getCaseId() {
		return caseId;
	}

	public UUID getReporterId() {
		return reporterId;
	}

	public ReportReason getReason() {
		return reason;
	}

	public String getDetails() {
		return details;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
