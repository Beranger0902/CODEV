package com.novacore.community.application;

import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Communautés : créations, adhésions, publications. */
@Component
class CommunityDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	CommunityDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Communautés";
	}

	@Override
	public int order() {
		return 50;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("communities.total", "Communautés",
						DashboardContributor.count(jdbc, "select count(*) from communities where hidden_by_moderation = false")),
				new Indicator("communities.new", "Communautés créées sur la période",
						DashboardContributor.count(jdbc, "select count(*) from communities where created_at >= ?", since)),
				new Indicator("communities.posts", "Publications sur la période",
						DashboardContributor.count(jdbc, "select count(*) from community_posts where created_at >= ?", since)));
	}

}
