package com.novacore.moderation.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.identity.AccountStanding;

public final class ModerationViews {

	private ModerationViews() {
	}

	public record PersonView(UUID id, String username, String displayName) {
	}

	/** @param violations dossiers ayant abouti à une mesure contre ce compte */
	public record UserStandingView(AccountStanding account, long violations) {
	}

	/**
	 * Signalement vu par son auteur. Le détail de la décision (note du modérateur, sanction) n'est pas
	 * communiqué : seulement l'issue.
	 *
	 * @param outcome PENDING, ACTION_TAKEN ou NO_VIOLATION
	 */
	public record MyReportView(UUID id, String targetType, UUID targetId, String contentTitle, String reason,
			String details, Instant createdAt, String outcome) {
	}

	public record CaseSummary(UUID id, String targetType, UUID targetId, String status, int reportCount,
			String dominantReason, String contentTitle, String contentExcerpt, PersonView author, boolean escalated,
			Instant firstReportedAt, Instant lastReportedAt) {
	}

	public record ReportEntry(UUID id, PersonView reporter, String reason, String details, Instant createdAt) {
	}

	/** Contenu tel qu'il est maintenant (null dans {@link CaseDetail} s'il n'existe plus). */
	public record CurrentContent(String title, String excerpt, boolean hidden, boolean removable,
			boolean restorable) {
	}

	public record DecisionView(PersonView decidedBy, Instant decidedAt, String contentAction, String suspension,
			Instant suspendedUntil, boolean authorWarned, String note) {
	}

	/**
	 * @param authorPriorViolations autres dossiers de cet auteur ayant abouti à une mesure (récidive)
	 * @param decision null tant que le dossier est ouvert
	 */
	public record CaseDetail(UUID id, String targetType, UUID targetId, String status, int reportCount,
			String dominantReason, String contentTitle, String contentExcerpt, CurrentContent currentContent,
			PersonView author, AccountStanding authorStanding, long authorPriorViolations, boolean escalated,
			Instant firstReportedAt, Instant lastReportedAt, List<ReportEntry> reports, DecisionView decision) {
	}

}
