package com.novacore.feed.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Export des données personnelles — publications, commentaires, réactions, favoris, abonnements. */
@Component
class FeedPersonalData implements PersonalDataContributor {

	private final JdbcClient jdbc;

	FeedPersonalData(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String section() {
		return "feed";
	}

	@Override
	public int order() {
		return 30;
	}

	@Override
	public Object export(UUID userId) {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("posts", PersonalDataContributor.rows(jdbc,
				"select id, type, category, visibility, status, body, link_url, project_id, shared_post_id, created_at, published_at, edited_at, hidden_by_moderation from feed_posts where author_id = ? order by created_at",
				userId));
		data.put("comments", PersonalDataContributor.rows(jdbc,
				"select id, post_id, parent_id, body, created_at, edited_at from feed_comments where author_id = ? order by created_at",
				userId));
		data.put("reactions", PersonalDataContributor.rows(jdbc,
				"select post_id, type, created_at from feed_reactions where user_id = ? order by created_at",
				userId));
		data.put("bookmarks", PersonalDataContributor.rows(jdbc,
				"select post_id, created_at from feed_bookmarks where user_id = ? order by created_at",
				userId));
		data.put("following", PersonalDataContributor.rows(jdbc,
				"select followee_id as user_id, created_at from feed_follows where follower_id = ? order by created_at",
				userId));
		data.put("followers", PersonalDataContributor.rows(jdbc,
				"select follower_id as user_id, created_at from feed_follows where followee_id = ? order by created_at",
				userId));
		return data;
	}

}
