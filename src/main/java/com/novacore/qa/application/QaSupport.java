package com.novacore.qa.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Petites règles de saisie communes aux services du module. */
final class QaSupport {

	private QaSupport() {
	}

	static String requireText(String value, String code, String message) {
		if (!StringUtils.hasText(value)) {
			throw ApiException.badRequest(code, message);
		}
		return value.trim();
	}

	static String trimToNull(String value) {
		return StringUtils.hasText(value) ? value.trim() : null;
	}

	/** Pour le code et les messages d'erreur : l'indentation compte, on ne retire que les lignes vides autour. */
	static String blockOrNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		return value.replaceAll("^(?:[ \\t]*\\R)+", "").stripTrailing();
	}

	/**
	 * Lien de source affiché tel quel par le frontend : seuls http et https sont admis
	 * (pas de {@code javascript:} ni de {@code data:}).
	 */
	static String httpUrlOrNull(String value) {
		String url = trimToNull(value);
		if (url == null) {
			return null;
		}
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
			if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null) {
				return url;
			}
		}
		catch (URISyntaxException ex) {
			// traité ci-dessous
		}
		throw ApiException.badRequest("INVALID_SOURCE_URL", "La source doit être une adresse http(s) valide.");
	}

	static <E extends Enum<E>> E parse(Class<E> type, String value, String code) {
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw ApiException.badRequest(code, "Valeur invalide : " + value);
		}
	}

}
