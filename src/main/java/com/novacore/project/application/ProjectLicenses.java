package com.novacore.project.application;

import java.util.List;
import java.util.Locale;

import com.novacore.shared.error.ApiException;
import org.springframework.util.StringUtils;

/** Licences proposées pour un projet (identifiants SPDX), plus « propriétaire » si le code n'est pas ouvert. */
public final class ProjectLicenses {

	public static final List<String> ALLOWED = List.of("MIT", "Apache-2.0", "GPL-3.0-or-later", "LGPL-3.0-or-later",
			"AGPL-3.0-or-later", "MPL-2.0", "BSD-2-Clause", "BSD-3-Clause", "ISC", "Unlicense", "CC0-1.0", "CC-BY-4.0",
			"CC-BY-SA-4.0", "PROPRIETARY");

	private ProjectLicenses() {
	}

	/** Forme canonique de la licence (casse SPDX), {@code null} si vide ; refuse une licence inconnue. */
	public static String normalize(String license) {
		if (!StringUtils.hasText(license)) {
			return null;
		}
		String wanted = license.strip().toLowerCase(Locale.ROOT);
		return ALLOWED.stream()
			.filter(l -> l.toLowerCase(Locale.ROOT).equals(wanted))
			.findFirst()
			.orElseThrow(() -> ApiException.badRequest("INVALID_LICENSE",
					"Licence inconnue : " + license + ". Licences acceptées : " + String.join(", ", ALLOWED) + "."));
	}

}
