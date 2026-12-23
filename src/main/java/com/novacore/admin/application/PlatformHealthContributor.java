package com.novacore.admin.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Santé technique : événements entre modules restés sans traitement (table de Spring Modulith).
 * Un événement bloqué signifie qu'un effet attendu (nettoyage d'un compte supprimé…) n'a pas eu lieu.
 */
@Component
class PlatformHealthContributor implements DashboardContributor {

	private static final Duration STUCK_AFTER = Duration.ofMinutes(15);

	private final JdbcClient jdbc;

	PlatformHealthContributor(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Plateforme";
	}

	@Override
	public int order() {
		return 900;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(new Indicator("events.pending", "Événements en attente de traitement",
				DashboardContributor.count(jdbc, "select count(*) from event_publication where completion_date is null")));
	}

	@Override
	public List<Alert> alerts(Instant now) {
		long stuck = DashboardContributor.count(jdbc,
				"select count(*) from event_publication where completion_date is null and publication_date < ?",
				now.minus(STUCK_AFTER));
		return List.of(Alert.critical("EVENTS_STUCK",
				"Des événements entre modules ne sont pas traités depuis plus de 15 minutes (voir les journaux).", stuck));
	}

}
