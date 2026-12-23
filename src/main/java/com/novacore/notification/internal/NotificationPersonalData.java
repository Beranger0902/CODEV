package com.novacore.notification.internal;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — notifications reçues. */
@Component
class NotificationPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	NotificationPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "notifications";
	}

	@Override
	public int order() {
		return 80;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("notifications", PersonalDataContributor.rows(jdbc,
				"select type, title, message, link, created_at, read_at from notifications where recipient_id = ? order by created_at",
				userId));
		return data;
	}

}
