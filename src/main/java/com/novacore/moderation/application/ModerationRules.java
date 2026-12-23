package com.novacore.moderation.application;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;

import com.novacore.moderation.domain.ReportReason;
import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Règles de la grille de sanctions, sans dépendance : testables isolément. */
final class ModerationRules {

	/** Un modérateur suspend jusqu'à 30 jours ; au-delà (et le bannissement), c'est un administrateur. */
	static final int MODERATOR_MAX_DAYS = 30;

	static final int ADMIN_MAX_DAYS = 365;

	static final int DAILY_REPORT_LIMIT = 20;

	static final int MIN_OTHER_DETAILS = 10;

	private ModerationRules() {
	}

	/**
	 * Fin de suspension demandée : null pour aucune suspension, {@link Instant#MAX} pour un bannissement.
	 */
	static Instant suspensionEnd(Integer days, boolean permanent, Moderator actor, Instant now) {
		if (permanent && days != null) {
			throw ApiException.badRequest("INVALID_SUSPENSION",
					"Choisissez une durée ou une suspension définitive, pas les deux.");
		}
		if (permanent) {
			if (!actor.admin()) {
				throw ApiException.forbidden("PERMANENT_BAN_ADMIN_ONLY",
						"Le bannissement définitif est réservé aux administrateurs. Transmettez le dossier.");
			}
			return Instant.MAX;
		}
		if (days == null) {
			return null;
		}
		int max = actor.admin() ? ADMIN_MAX_DAYS : MODERATOR_MAX_DAYS;
		if (days < 1 || days > max) {
			throw ApiException.badRequest("INVALID_SUSPENSION",
					"La durée de suspension doit être comprise entre 1 et " + max + " jours.");
		}
		return now.plus(Duration.ofDays(days));
	}

	/** Le motif « autre » n'est exploitable qu'avec des précisions. */
	static void checkDetails(ReportReason reason, String details) {
		if ((reason == ReportReason.OTHER || reason == ReportReason.COPYRIGHT)
				&& (!StringUtils.hasText(details) || details.strip().length() < MIN_OTHER_DETAILS)) {
			throw ApiException.badRequest("DETAILS_REQUIRED",
					"Précisez le problème (" + MIN_OTHER_DETAILS + " caractères minimum) pour le motif « autre ».");
		}
	}

	/** Motif le plus fréquent ; à égalité, le premier dans l'ordre de l'énumération l'emporte (résultat stable). */
	static ReportReason dominantReason(Map<ReportReason, Long> counts) {
		return counts.entrySet()
			.stream()
			.max(Comparator.<Map.Entry<ReportReason, Long>>comparingLong(Map.Entry::getValue)
				.thenComparing(e -> -e.getKey().ordinal()))
			.map(Map.Entry::getKey)
			.orElse(null);
	}

}
