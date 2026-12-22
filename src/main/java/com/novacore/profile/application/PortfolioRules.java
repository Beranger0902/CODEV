package com.novacore.profile.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Règles de saisie du portfolio, sans dépendance : testables isolément. */
final class PortfolioRules {

	static final int MAX_ITEMS = 20;

	static final int MAX_TECHNOLOGIES = 10;

	private PortfolioRules() {
	}

	/**
	 * Lien affiché tel quel sur le profil : seuls http et https avec un hôte sont admis
	 * (pas de {@code javascript:} ni de {@code data:}).
	 */
	static String httpUrlOrNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String url = value.trim();
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
			if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null && url.length() <= 300) {
				return url;
			}
		}
		catch (URISyntaxException ex) {
			// traité ci-dessous
		}
		throw ApiException.badRequest("INVALID_URL", "Lien invalide : " + url);
	}

	/** Pas de date dans le futur, et la fin ne précède pas le début. Fin absente = réalisation en cours. */
	static void checkDates(LocalDate startedOn, LocalDate endedOn, LocalDate today) {
		if ((startedOn != null && startedOn.isAfter(today)) || (endedOn != null && endedOn.isAfter(today))) {
			throw ApiException.badRequest("INVALID_DATES", "Les dates ne peuvent pas être dans le futur.");
		}
		if (endedOn != null && startedOn == null) {
			throw ApiException.badRequest("INVALID_DATES", "Indiquez la date de début si vous précisez une date de fin.");
		}
		if (startedOn != null && endedOn != null && endedOn.isBefore(startedOn)) {
			throw ApiException.badRequest("INVALID_DATES", "La date de fin précède la date de début.");
		}
	}

	static List<UUID> distinctTechnologies(List<UUID> ids) {
		if (ids == null) {
			return List.of();
		}
		List<UUID> distinct = ids.stream().distinct().toList();
		if (distinct.stream().anyMatch(Objects::isNull)) {
			throw ApiException.badRequest("UNKNOWN_TECHNOLOGY", "Une ou plusieurs technologies sont inconnues.");
		}
		if (distinct.size() > MAX_TECHNOLOGIES) {
			throw ApiException.badRequest("TOO_MANY_TECHNOLOGIES",
					"Pas plus de " + MAX_TECHNOLOGIES + " technologies par réalisation.");
		}
		return distinct;
	}

	/** Le nouvel ordre doit citer chaque réalisation exactement une fois. */
	static void checkOrder(List<UUID> requested, List<UUID> existing) {
		if (requested == null || requested.size() != existing.size()
				|| requested.stream().distinct().count() != existing.size() || !requested.containsAll(existing)) {
			throw ApiException.badRequest("INVALID_ORDER",
					"L'ordre doit citer chaque réalisation du portfolio exactement une fois.");
		}
	}

}
