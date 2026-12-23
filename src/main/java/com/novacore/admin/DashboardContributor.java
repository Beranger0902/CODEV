package com.novacore.admin;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Indicateurs et alertes d'un module pour le tableau de bord d'administration.
 * Les valeurs sont des agrégats : aucune donnée personnelle ne remonte.
 */
public interface DashboardContributor {

	/** Rubrique du tableau de bord (ex. « Membres »). */
	String section();

	/** Ordre d'affichage de la rubrique (croissant). */
	default int order() {
		return 100;
	}

	/** Indicateurs, dont certains portent sur la période {@code [since, now[}. */
	List<Indicator> indicators(Instant since, Instant now);

	/** Situations qui demandent une action (file de modération en retard…). */
	default List<Alert> alerts(Instant now) {
		return List.of();
	}

	/** @param key identifiant stable ; @param label libellé affiché */
	record Indicator(String key, String label, long value) {
	}

	/**
	 * @param severity INFO, WARNING ou CRITICAL
	 * @param code identifiant stable de l'alerte
	 */
	record Alert(String severity, String code, String message, long count) {

		public static Alert warning(String code, String message, long count) {
			return new Alert("WARNING", code, message, count);
		}

		public static Alert critical(String code, String message, long count) {
			return new Alert("CRITICAL", code, message, count);
		}

	}

	/** Compte en SQL ; les {@link Instant} sont convertis pour le pilote PostgreSQL. */
	static long count(JdbcClient jdbc, String sql, Object... params) {
		JdbcClient.StatementSpec statement = jdbc.sql(sql);
		for (Object param : params) {
			statement = statement.param(param instanceof Instant instant ? Timestamp.from(instant) : param);
		}
		Long value = statement.query(Long.class).single();
		return value == null ? 0 : value;
	}

}
