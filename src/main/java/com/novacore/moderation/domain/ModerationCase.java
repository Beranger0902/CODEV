package com.novacore.moderation.domain;

import java.time.Instant;
import java.util.UUID;

import com.novacore.moderation.ReportTargetType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Dossier de modération : regroupe les signalements d'un même contenu tant qu'il est ouvert, puis porte
 * la décision. Le titre et l'extrait figent le contenu au premier signalement (preuve conservée même
 * après suppression).
 */
@Entity
@Table(name = "moderation_cases")
public class ModerationCase {

	static final int MAX_TITLE = 200;

	static final int MAX_EXCERPT = 1000;

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private ReportTargetType targetType;

	@Column(nullable = false, updatable = false)
	private UUID targetId;

	@Column(updatable = false)
	private UUID targetAuthorId;

	@Column(updatable = false)
	private String contentTitle;

	@Column(updatable = false)
	private String contentExcerpt;

	/** Espace délégué (communauté) dont les responsables peuvent traiter le dossier. */
	@Column(updatable = false)
	private UUID scopeId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CaseStatus status = CaseStatus.OPEN;

	/** Tenu à jour par UPDATE atomique (signalements simultanés), jamais par le flush de l'entité. */
	@Column(nullable = false, insertable = false, updatable = false)
	private int reportCount;

	@Column(nullable = false, updatable = false)
	private Instant firstReportedAt;

	@Column(nullable = false, updatable = false)
	private Instant lastReportedAt;

	private UUID decidedBy;

	private Instant decidedAt;

	@Enumerated(EnumType.STRING)
	private ContentAction contentAction;

	@Enumerated(EnumType.STRING)
	private SuspensionKind suspension;

	private Instant suspendedUntil;

	@Column(nullable = false)
	private boolean authorWarned;

	@Column(nullable = false)
	private boolean escalated;

	private String decisionNote;

	@Version
	private long version;

	protected ModerationCase() {
	}

	public static ModerationCase open(ReportTargetType targetType, UUID targetId, UUID targetAuthorId, String title,
			String excerpt, UUID scopeId, Instant now) {
		ModerationCase c = new ModerationCase();
		c.id = UUID.randomUUID();
		c.targetType = targetType;
		c.targetId = targetId;
		c.targetAuthorId = targetAuthorId;
		c.contentTitle = truncate(title, MAX_TITLE);
		c.contentExcerpt = truncate(excerpt, MAX_EXCERPT);
		c.scopeId = scopeId;
		c.firstReportedAt = now;
		c.lastReportedAt = now;
		return c;
	}

	public void dismiss(UUID moderatorId, String note, Instant now) {
		requireOpen();
		status = CaseStatus.DISMISSED;
		decide(moderatorId, note, now);
	}

	/** Au moins une mesure est exigée en amont : sinon, c'est un classement sans suite. */
	public void resolve(UUID moderatorId, String note, Instant now, ContentAction contentAction,
			SuspensionKind suspension, Instant suspendedUntil, boolean authorWarned) {
		requireOpen();
		status = CaseStatus.RESOLVED;
		this.contentAction = contentAction;
		this.suspension = suspension;
		this.suspendedUntil = suspendedUntil;
		this.authorWarned = authorWarned;
		decide(moderatorId, note, now);
	}

	public void escalate() {
		requireOpen();
		escalated = true;
	}

	public void markRestored() {
		if (contentAction != ContentAction.HIDDEN) {
			throw new IllegalStateException("Seul un contenu masqué peut être rétabli.");
		}
		contentAction = ContentAction.RESTORED;
	}

	public boolean isOpen() {
		return status == CaseStatus.OPEN;
	}

	private void decide(UUID moderatorId, String note, Instant now) {
		decidedBy = moderatorId;
		decidedAt = now;
		decisionNote = note;
	}

	private void requireOpen() {
		if (!isOpen()) {
			throw new IllegalStateException("Ce dossier est déjà traité.");
		}
	}

	static String truncate(String value, int max) {
		if (value == null) {
			return null;
		}
		String clean = value.strip();
		return clean.length() <= max ? clean : clean.substring(0, max - 1).stripTrailing() + "…";
	}

	public UUID getId() {
		return id;
	}

	public ReportTargetType getTargetType() {
		return targetType;
	}

	public UUID getTargetId() {
		return targetId;
	}

	public UUID getScopeId() {
		return scopeId;
	}

	public UUID getTargetAuthorId() {
		return targetAuthorId;
	}

	public String getContentTitle() {
		return contentTitle;
	}

	public String getContentExcerpt() {
		return contentExcerpt;
	}

	public CaseStatus getStatus() {
		return status;
	}

	public int getReportCount() {
		return reportCount;
	}

	public Instant getFirstReportedAt() {
		return firstReportedAt;
	}

	public Instant getLastReportedAt() {
		return lastReportedAt;
	}

	public UUID getDecidedBy() {
		return decidedBy;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}

	public ContentAction getContentAction() {
		return contentAction;
	}

	public SuspensionKind getSuspension() {
		return suspension;
	}

	public Instant getSuspendedUntil() {
		return suspendedUntil;
	}

	public boolean isAuthorWarned() {
		return authorWarned;
	}

	public boolean isEscalated() {
		return escalated;
	}

	public String getDecisionNote() {
		return decisionNote;
	}

}
