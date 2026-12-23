package com.novacore.moderation.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — signalements effectués par le membre. */
@Component
class ModerationPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	ModerationPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "reports";
	}

	@Override
	public int order() {
		return 90;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("reports", PersonalDataContributor.rows(jdbc,
				"select r.reason, r.details, r.created_at, c.target_type, c.target_id from moderation_reports r join moderation_cases c on c.id = r.case_id where r.reporter_id = ? order by r.created_at",
				userId));
		return data;
	}

}
