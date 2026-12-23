package com.novacore.search;

import java.util.List;
import java.util.UUID;

/**
 * Contrat implémenté par chaque module qui participe à la recherche générale.
 * Le fournisseur filtre lui-même ce que le visiteur a le droit de voir.
 */
public interface SearchProvider {

	/** Type de résultat, stable (PROFILE, PROJECT, QUESTION, COMMUNITY, TECHNOLOGY…). */
	String type();

	/** Ordre d'affichage du groupe dans les résultats (croissant). */
	default int order() {
		return 100;
	}

	/**
	 * @param term texte recherché, déjà nettoyé (au moins deux caractères)
	 * @param viewerId visiteur connecté, ou {@code null}
	 */
	SearchResults search(String term, UUID viewerId, int limit);

	/** Mots-clés commençant par {@code prefix} (noms de technologies, étiquettes…). */
	default List<String> suggest(String prefix, int limit) {
		return List.of();
	}

	record SearchResults(long total, List<SearchHit> hits) {

		public static SearchResults empty() {
			return new SearchResults(0, List.of());
		}

	}

}
