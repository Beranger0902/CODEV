package com.novacore.search;

import java.util.List;
import java.util.UUID;

/**
 * Un résultat de recherche, quelle que soit sa nature.
 *
 * @param link chemin de la ressource dans l'API (ex. {@code /api/v1/projects/…})
 * @param tags compétences ou étiquettes associées, pour l'affichage
 */
public record SearchHit(String type, UUID id, String title, String excerpt, String link, List<String> tags) {

	/** Extrait court et sur une ligne, pour la liste de résultats. */
	public static String excerpt(String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		String flat = text.replaceAll("\\s+", " ").strip();
		return flat.length() <= 200 ? flat : flat.substring(0, 197) + "…";
	}

}
