package com.novacore.qa.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — questions, réponses, commentaires, votes. */
@Component
class QaPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	QaPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "questionsAndAnswers";
	}

	@Override
	public int order() {
		return 40;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("questions", PersonalDataContributor.rows(jdbc,
				"select id, title, body, code_snippet, error_message, expected_result, attempts, category, status, score, answer_count, created_at, updated_at from qa_questions where author_id = ? order by created_at",
				userId));
		data.put("answers", PersonalDataContributor.rows(jdbc,
				"select id, question_id, body, source_url, score, accepted, created_at, updated_at from qa_answers where author_id = ? order by created_at",
				userId));
		data.put("comments", PersonalDataContributor.rows(jdbc,
				"select id, question_id, target_type, target_id, body, created_at from qa_comments where author_id = ? order by created_at",
				userId));
		data.put("votes", PersonalDataContributor.rows(jdbc,
				"select question_id, target_type, target_id, direction, created_at from qa_votes where voter_id = ? order by created_at",
				userId));
		return data;
	}

}
