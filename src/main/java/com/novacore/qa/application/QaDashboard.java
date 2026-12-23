package com.novacore.qa.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tableau de bord d'administration — Entraide : questions, réponses, questions restées sans réponse. */
@Component
class QaDashboard implements DashboardContributor {

	private final JdbcClient jdbc;

	QaDashboard(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "Questions et réponses";
	}

	@Override
	public int order() {
		return 30;
	}

	@Override
	public List<Indicator> indicators(Instant since, Instant now) {
		return List.of(
				new Indicator("qa.questions", "Questions posées sur la période",
						DashboardContributor.count(jdbc, "select count(*) from qa_questions where created_at >= ?", since)),
				new Indicator("qa.answers", "Réponses sur la période",
						DashboardContributor.count(jdbc, "select count(*) from qa_answers where created_at >= ?", since)),
				new Indicator("qa.unanswered", "Questions ouvertes sans réponse",
						DashboardContributor.count(jdbc, "select count(*) from qa_questions where status = 'OPEN' and answer_count = 0")));
	}

	@Override
	public List<Alert> alerts(Instant now) {
		return List.of(Alert.warning("QA_UNANSWERED", "Des questions attendent une première réponse depuis plus de 7 jours.",
				DashboardContributor.count(jdbc,
						"select count(*) from qa_questions where status = 'OPEN' and answer_count = 0 and created_at < ?",
						now.minus(Duration.ofDays(7)))));
	}

}
