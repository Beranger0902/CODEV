package com.novacore.feed.application;

import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Fil d'actualité : publications et commentaires. */
@Component
class FeedDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	FeedDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Fil d'actualité";
	}

	@Override
	public int order() {
		return 60;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("feed.posts", "Publications sur la période",
						DashboardContributor.count(jdbc, "select count(*) from feed_posts where status = 'PUBLISHED' and created_at >= ?", since)),
				new Indicator("feed.comments", "Commentaires sur la période",
						DashboardContributor.count(jdbc, "select count(*) from feed_comments where created_at >= ?", since)));
	}

}
