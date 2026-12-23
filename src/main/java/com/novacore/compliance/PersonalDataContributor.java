package com.novacore.compliance;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Part d'un module dans l'export des données personnelles d'un membre.
 * Ne renvoie que ce que le membre a produit ou qui le concerne directement, jamais de secret
 * (mot de passe, jetons) ni de donnée personnelle d'un tiers au-delà de son identifiant.
 */
public interface PersonalDataContributor {

	/** Nom de la rubrique dans l'export (ex. {@code "questions"}). */
	String section();

	/** Ordre de la rubrique dans l'export (croissant). */
	default int order() {
		return 100;
	}

	/** Données de la rubrique ; sérialisées en JSON telles quelles. */
	Object export(UUID userId);

	/**
	 * Lignes SQL prêtes pour l'export : noms de colonnes conservés, dates converties en {@link Instant}.
	 * Les colonnes sont choisies explicitement par chaque module.
	 */
	static List<Map<String, Object>> rows(JdbcClient jdbc, String sql, Object... params) {
		JdbcClient.StatementSpec statement = jdbc.sql(sql);
		for (Object param : params) {
			statement = statement.param(param);
		}
		return statement.query().listOfRows().stream().map(PersonalDataContributor::clean).toList();
	}

	private static Map<String, Object> clean(Map<String, Object> row) {
		Map<String, Object> result = new LinkedHashMap<>();
		row.forEach((key, value) -> result.put(key, value instanceof Timestamp ts ? ts.toInstant() : value));
		return result;
	}

}
