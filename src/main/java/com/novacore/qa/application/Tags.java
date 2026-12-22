package com.novacore.qa.application;

import java.text.Normalizer;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Normalisation des mots-clés : « #Spring Boot » et « spring-boot » désignent le même mot-clé. */
final class Tags {

	static final int MAX_TAGS = 5;

	private static final Pattern VALID = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}+#.\\-]{0,29}");

	private Tags() {
	}

	static List<String> normalize(Collection<String> raw) {
		if (raw == null) {
			return List.of();
		}
		Set<String> tags = new LinkedHashSet<>();
		for (String value : raw) {
			if (StringUtils.hasText(value)) {
				tags.add(normalizeOne(value));
			}
		}
		if (tags.size() > MAX_TAGS) {
			throw ApiException.badRequest("TOO_MANY_TAGS", "Pas plus de " + MAX_TAGS + " mots-clés.");
		}
		return List.copyOf(tags);
	}

	static String normalizeOne(String raw) {
		String tag = raw.strip();
		while (tag.startsWith("#")) {
			tag = tag.substring(1).strip();
		}
		tag = Normalizer.normalize(tag, Normalizer.Form.NFC).toLowerCase(Locale.ROOT).replaceAll("\\s+", "-");
		if (!VALID.matcher(tag).matches()) {
			throw ApiException.badRequest("INVALID_TAG",
					"Mot-clé invalide : lettres, chiffres et « + # . - » uniquement, 30 caractères au plus.");
		}
		return tag;
	}

}
