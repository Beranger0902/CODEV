package com.novacore.project.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — équipes, candidatures, invitations, tâches, discussions. */
@Component
class ProjectPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	ProjectPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "projects";
	}

	@Override
	public int order() {
		return 50;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("memberships", PersonalDataContributor.rows(jdbc,
				"select m.project_id, p.name as project_name, m.role, m.joined_at from project_members m join projects p on p.id = m.project_id where m.user_id = ? order by m.joined_at",
				userId));
		data.put("applications", PersonalDataContributor.rows(jdbc,
				"select project_id, role_id, message, status, created_at, decided_at from project_applications where applicant_id = ? order by created_at",
				userId));
		data.put("invitationsReceived", PersonalDataContributor.rows(jdbc,
				"select project_id, role_id, message, status, created_at, responded_at from project_invitations where invitee_id = ? order by created_at",
				userId));
		data.put("tasks", PersonalDataContributor.rows(jdbc,
				"select id, project_id, title, description, status, priority, due_date, created_at, (assignee_id = ?) as assigned_to_me from tasks where created_by = ? or assignee_id = ? order by created_at",
				userId, userId, userId));
		data.put("threads", PersonalDataContributor.rows(jdbc,
				"select id, project_id, title, body, created_at, edited_at from project_threads where author_id = ? order by created_at",
				userId));
		data.put("threadComments", PersonalDataContributor.rows(jdbc,
				"select id, thread_id, body, created_at, edited_at from project_thread_comments where author_id = ? order by created_at",
				userId));
		return data;
	}

}
