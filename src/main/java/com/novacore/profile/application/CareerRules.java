package com.novacore.profile.application;

import java.time.LocalDate;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Règles de saisie du parcours (formation, expériences, certifications), testables isolément. */
final class CareerRules {

	static final int MAX_EDUCATION = 20;

	static final int MAX_EXPERIENCES = 30;

	static final int MAX_CERTIFICATIONS = 30;

	private CareerRules() {
	}

	static String requireText(String value, int max, String code, String label) {
		if (!StringUtils.hasText(value)) {
			throw ApiException.badRequest(code, label + " est obligatoire.");
		}
		return limit(value, max, code, label);
	}

	static String optionalText(String value, int max, String code, String label) {
		return StringUtils.hasText(value) ? limit(value, max, code, label) : null;
	}

	static void checkCount(int count, int max, String code, String label) {
		if (count > max) {
			throw ApiException.badRequest(code, "Pas plus de " + max + " " + label + ".");
		}
	}

	/** Une expérience a toujours une date de début ; sa fin absente signifie « poste actuel ». */
	static void checkExperienceDates(LocalDate startedOn, LocalDate endedOn, LocalDate today) {
		if (startedOn == null) {
			throw ApiException.badRequest("INVALID_DATES", "La date de début de l'expérience est obligatoire.");
		}
		PortfolioRules.checkDates(startedOn, endedOn, today);
	}

	/** Délivrée dans le passé ; l'expiration peut être future mais pas antérieure à la délivrance. */
	static void checkCertificationDates(LocalDate issuedOn, LocalDate expiresOn, LocalDate today) {
		if (issuedOn != null && issuedOn.isAfter(today)) {
			throw ApiException.badRequest("INVALID_DATES", "La date de délivrance ne peut pas être dans le futur.");
		}
		if (issuedOn != null && expiresOn != null && expiresOn.isBefore(issuedOn)) {
			throw ApiException.badRequest("INVALID_DATES", "L'expiration précède la délivrance.");
		}
	}

	private static String limit(String value, int max, String code, String label) {
		String clean = value.strip();
		if (clean.length() > max) {
			throw ApiException.badRequest(code, label + " est trop long (" + max + " caractères maximum).");
		}
		return clean;
	}

}
