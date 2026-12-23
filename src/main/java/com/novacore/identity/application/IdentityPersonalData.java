package com.novacore.identity.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — compte (sans secret), rôles, sessions. */
@Component
class IdentityPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	IdentityPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "account";
	}

	@Override
	public int order() {
		return 10;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("account", PersonalDataContributor.rows(jdbc,
				"select id, email, username, display_name, status, created_at, email_verified_at, terms_version, terms_accepted_at, age_confirmed_at, pending_email, username_changed_at, deactivated_at, deletion_scheduled_at, suspended_until, suspension_reason from user_accounts where id = ?",
				userId));
		data.put("roles", PersonalDataContributor.rows(jdbc,
				"select role from user_roles where user_id = ? order by role",
				userId));
		data.put("sessions", PersonalDataContributor.rows(jdbc,
				"select created_at, last_used_at, expires_at, revoked_at, user_agent, ip_address from user_sessions where user_id = ? order by created_at desc",
				userId));
		return data;
	}

}
