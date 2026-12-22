package com.novacore.feed.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Règles de saisie du fil, sans dépendance : testables isolément. */
final class FeedRules {

	static final int MAX_BODY = 5000;

	static final int MAX_COMMENT = 2000;

	static final int MAX_IMAGES = 4;

	static final int MAX_TECHNOLOGIES = 5;

	static final int MAX_PINNED = 3;

	static final int MAX_PAGE = 50;

	/** Curseur de départ : avant toute publication possible. */
	static final Cursor START = new Cursor(Instant.parse("9999-12-31T00:00:00Z"),
			UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"));

	private FeedRules() {
	}

	record Cursor(Instant publishedAt, UUID id) {
	}

	/** Curseur opaque pour le client : « secondes.nanosecondes_identifiant ». */
	static String encode(Instant publishedAt, UUID id) {
		return publishedAt.getEpochSecond() + "." + publishedAt.getNano() + "_" + id;
	}

	static Cursor decode(String cursor) {
		if (!StringUtils.hasText(cursor)) {
			return START;
		}
		try {
			int sep = cursor.indexOf('_');
			String[] time = cursor.substring(0, sep).split("\\.");
			return new Cursor(Instant.ofEpochSecond(Long.parseLong(time[0]), Long.parseLong(time[1])),
					UUID.fromString(cursor.substring(sep + 1)));
		}
		catch (RuntimeException ex) {
			throw ApiException.badRequest("INVALID_CURSOR", "Curseur de pagination invalide.");
		}
	}

	static int pageSize(int requested) {
		return requested <= 0 ? 20 : Math.min(requested, MAX_PAGE);
	}

	static String text(String value, int max, String code, String label) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String clean = value.strip();
		if (clean.length() > max) {
			throw ApiException.badRequest(code, label + " est trop long (" + max + " caractères maximum).");
		}
		return clean;
	}

	/** Lien publié : http(s) avec un hôte, 500 caractères au plus. */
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
