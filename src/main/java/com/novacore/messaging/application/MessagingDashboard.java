package com.novacore.messaging.application;

import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Messagerie : volumes uniquement, jamais de contenu. */
@Component
class MessagingDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	MessagingDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Messagerie";
	}

	@Override
	public int order() {
		return 70;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("messaging.messages", "Messages sur la période",
						DashboardContributor.count(jdbc, "select count(*) from messages where created_at >= ?", since)),
				new Indicator("messaging.conversations", "Nouvelles conversations sur la période",
						DashboardContributor.count(jdbc, "select count(*) from conversations where created_at >= ?", since)));
	}

}
