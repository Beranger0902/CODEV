package com.novacore.community.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — adhésions, publications, commentaires. */
@Component
class CommunityPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	CommunityPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "communities";
	}

	@Override
	public int order() {
		return 60;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("memberships", PersonalDataContributor.rows(jdbc,
				"select m.community_id, c.name as community_name, m.role, m.status, m.joined_at from community_members m join communities c on c.id = m.community_id where m.user_id = ? order by m.joined_at",
				userId));
		data.put("posts", PersonalDataContributor.rows(jdbc,
				"select id, community_id, kind, title, body, link_url, created_at, edited_at, hidden_by_moderation from community_posts where author_id = ? order by created_at",
				userId));
		data.put("comments", PersonalDataContributor.rows(jdbc,
				"select id, post_id, body, created_at, edited_at from community_comments where author_id = ? order by created_at",
				userId));
		return data;
	}

}
