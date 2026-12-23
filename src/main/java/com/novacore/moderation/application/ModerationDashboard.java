package com.novacore.moderation.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Modération : file des signalements et retards de traitement. */
@Component
class ModerationDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	ModerationDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Modération";
	}

	@Override
	public int order() {
		return 20;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("moderation.open", "Dossiers ouverts",
						DashboardContributor.count(jdbc, "select count(*) from moderation_cases where status = 'OPEN'")),
				new Indicator("moderation.escalated", "Dossiers transmis aux administrateurs",
						DashboardContributor.count(jdbc, "select count(*) from moderation_cases where status = 'OPEN' and escalated = true")),
				new Indicator("moderation.reports", "Signalements sur la période",
						DashboardContributor.count(jdbc, "select count(*) from moderation_reports where created_at >= ?", since)),
				new Indicator("moderation.decided", "Décisions sur la période",
						DashboardContributor.count(jdbc, "select count(*) from moderation_cases where decided_at >= ?", since)));
	}

	@Override
	public List<Alert> alerts(Instant now) {
		return List.of(
				Alert.warning("MODERATION_BACKLOG", "Des signalements attendent une décision depuis plus de 48 heures.",
						DashboardContributor.count(jdbc,
								"select count(*) from moderation_cases where status = 'OPEN' and first_reported_at < ?",
								now.minus(Duration.ofHours(48)))),
				Alert.warning("MODERATION_ESCALATED", "Des dossiers de modération sont transmis aux administrateurs.",
						DashboardContributor.count(jdbc,
								"select count(*) from moderation_cases where status = 'OPEN' and escalated = true")));
	}

}
