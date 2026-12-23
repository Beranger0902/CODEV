package com.novacore.identity.application;

import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Membres : inscriptions, activité, comptes suspendus. */
@Component
class IdentityDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	IdentityDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Membres";
	}

	@Override
	public int order() {
		return 10;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("members.active", "Membres actifs",
						DashboardContributor.count(jdbc, "select count(*) from user_accounts where status = 'ACTIVE'")),
				new Indicator("members.new", "Nouvelles inscriptions sur la période",
						DashboardContributor.count(jdbc, "select count(*) from user_accounts where created_at >= ? and status <> 'DELETED'", since)),
				new Indicator("members.seen", "Membres connectés sur la période",
						DashboardContributor.count(jdbc, "select count(distinct user_id) from user_sessions where last_used_at >= ?", since)),
				new Indicator("members.pendingVerification", "Inscriptions non confirmées",
						DashboardContributor.count(jdbc, "select count(*) from user_accounts where status = 'PENDING_VERIFICATION'")),
				new Indicator("members.suspended", "Comptes suspendus",
						DashboardContributor.count(jdbc, "select count(*) from user_accounts where status = 'SUSPENDED'")));
	}

}
