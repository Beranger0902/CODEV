package com.novacore.feed.application;

import java.util.List;
import java.util.Locale;

import com.novacore.feed.application.FeedInputs.FeedQuery;
import com.novacore.feed.application.FeedRules.Cursor;
import com.novacore.feed.application.FeedViews.FeedPage;
import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostCategory;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.PostType;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Fil d'actualité chronologique, chargé par tranches. */
@Service
@Transactional(readOnly = true)
public class FeedService {

	private final PostRepository posts;

	private final FeedAssembler assembler;

	FeedService(PostRepository posts, FeedAssembler assembler) {
		this.posts = posts;
		this.assembler = assembler;
	}

	/**
	 * {@code scope} ALL : toutes les publications visibles ; FOLLOWING : celles de mes abonnements et les
	 * miennes (connexion requise). Le fil personnalisé par centres d'intérêt reste à étudier (« si utile »).
	 */
	public FeedPage timeline(Viewer viewer, FeedQuery query) {
		String scope = StringUtils.hasText(query.scope()) ? query.scope().trim().toUpperCase(Locale.ROOT) : "ALL";
		if (!scope.equals("ALL") && !scope.equals("FOLLOWING")) {
			throw ApiException.badRequest("INVALID_SCOPE", "Fil possible : ALL ou FOLLOWING.");
		}
		if (scope.equals("FOLLOWING") && !viewer.isAuthenticated()) {
			throw ApiException.unauthorized("AUTH_REQUIRED", "Connectez-vous pour voir le fil de vos abonnements.");
		}
		PostType type = FeedRules.parse(PostType.class, query.type(), null, "INVALID_TYPE");
		PostCategory category = FeedRules.parse(PostCategory.class, query.category(), null, "INVALID_CATEGORY");
		Cursor cursor = FeedRules.decode(query.cursor());
		int size = FeedRules.pageSize(query.size());
		List<Post> batch = posts.timeline(cursor.publishedAt(), cursor.id(), viewer.isAuthenticated(), type, category,
				query.technologyId(), scope.equals("FOLLOWING") ? viewer.id() : null, PageRequest.of(0, size + 1));
		boolean more = batch.size() > size;
		List<Post> page = more ? batch.subList(0, size) : batch;
		Post last = page.isEmpty() ? null : page.getLast();
		return new FeedPage(assembler.toViews(page, viewer),
				more && last != null ? FeedRules.encode(last.getPublishedAt(), last.getId()) : null);
	}

}
