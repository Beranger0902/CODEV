package com.novacore.project.application;

import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Projets : créations, recrutements, candidatures. */
@Component
class ProjectDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	ProjectDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Projets";
	}

	@Override
	public int order() {
		return 40;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("projects.new", "Projets créés sur la période",
						DashboardContributor.count(jdbc, "select count(*) from projects where created_at >= ?", since)),
				new Indicator("projects.recruiting", "Projets qui recrutent",
						DashboardContributor.count(jdbc, "select count(*) from projects where status = 'RECRUITING'")),
				new Indicator("projects.inProgress", "Projets en cours",
						DashboardContributor.count(jdbc, "select count(*) from projects where status = 'IN_PROGRESS'")),
				new Indicator("projects.applications", "Candidatures sur la période",
						DashboardContributor.count(jdbc, "select count(*) from project_applications where created_at >= ?", since)));
	}

}
