package com.novacore.community.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Règles de saisie des communautés, sans dépendance : testables isolément. */
final class CommunityRules {

	static final int MAX_OWNED = 10;

	static final int MAX_TECHNOLOGIES = 10;

	static final int MAX_DOMAINS = 5;

	static final int MAX_PINNED = 3;

	/** Une annonce prévient au plus ce nombre de membres (au-delà, l'épinglage suffit). */
	static final int ANNOUNCEMENT_RECIPIENTS = 1000;

	private CommunityRules() {
	}

	/** « Développeurs Java de Cotonou » → « developpeurs-java-de-cotonou ». */
	static String slugify(String name) {
		String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
		if (slug.length() > 70) {
			slug = slug.substring(0, 70).replaceAll("-+$", "");
		}
		return slug.isEmpty() ? "communaute" : slug;
	}

	static String requireText(String value, int min, int max, String code, String label) {
		String text = optionalText(value, max, code, label);
		if (text == null || text.length() < min) {
			throw ApiException.badRequest(code, label + " doit faire entre " + min + " et " + max + " caractères.");
		}
		return text;
	}

	static String optionalText(String value, int max, String code, String label) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String text = value.strip();
		if (text.length() > max) {
			throw ApiException.badRequest(code, label + " est trop long (" + max + " caractères maximum).");
		}
		return text;
	}

	static String country(String code) {
		if (!StringUtils.hasText(code)) {
			return null;
		}
		String normalized = code.strip().toUpperCase(Locale.ROOT);
		if (!normalized.matches("[A-Z]{2}")) {
			throw ApiException.badRequest("INVALID_COUNTRY", "Le code pays doit suivre la norme ISO (2 lettres).");
		}
		return normalized;
	}

	static String linkOrNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String url = value.strip();
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
			if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null && url.length() <= 500) {
				return url;
			}
		}
		catch (URISyntaxException ex) {
			// traité ci-dessous
		}
		throw ApiException.badRequest("INVALID_URL", "Le lien doit être une adresse http(s) valide.");
	}

	static List<UUID> distinct(List<UUID> ids, int max, String code, String message) {
		if (ids == null) {
			return List.of();
		}
		List<UUID> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
		if (distinct.size() > max) {
			throw ApiException.badRequest(code, message);
		}
		return distinct;
	}

	static <E extends Enum<E>> E parse(Class<E> type, String value, E defaultValue, String code) {
		if (!StringUtils.hasText(value)) {
			if (defaultValue == null) {
				throw ApiException.badRequest(code, "Valeur obligatoire.");
			}
			return defaultValue;
		}
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.badRequest(code, "Valeur invalide : " + value);
		}
	}

}
