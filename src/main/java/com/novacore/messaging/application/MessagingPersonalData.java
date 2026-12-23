package com.novacore.messaging.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — conversations, messages envoyés, blocages. */
@Component
class MessagingPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	MessagingPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "messages";
	}

	@Override
	public int order() {
		return 70;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("conversations", PersonalDataContributor.rows(jdbc,
				"select id, case when participant_a = ? then participant_b else participant_a end as other_participant_id, created_at, last_message_at from conversations where participant_a = ? or participant_b = ? order by created_at",
				userId, userId, userId));
		data.put("sent", PersonalDataContributor.rows(jdbc,
				"select id, conversation_id, body, link_url, project_id, created_at, removed_by_moderation from messages where sender_id = ? order by created_at",
				userId));
		data.put("blocked", PersonalDataContributor.rows(jdbc,
				"select blocked_id as user_id, created_at from user_blocks where blocker_id = ? order by created_at",
				userId));
		return data;
	}

}
