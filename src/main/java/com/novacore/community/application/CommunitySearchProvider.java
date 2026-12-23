package com.novacore.community.application;

import java.util.List;
import java.util.UUID;

import com.novacore.catalog.TechnologyView;
import com.novacore.community.application.CommunityViews.CommunitySummary;
import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/** Communautés non masquées, dans la recherche générale (comme dans le répertoire). */
@Component
class CommunitySearchProvider implements SearchProvider {

	private final CommunityService communities;

	CommunitySearchProvider(CommunityService communities) {
		this.communities = communities;
	}

	@Override
	public String type() {
		return "COMMUNITY";
	}

	@Override
	public int order() {
		return 40;
	}

	@Override
	public SearchResults search(String term, UUID viewerId, int limit) {
		Page<CommunitySummary> page = communities.directory(null, null, null, null, null, term, viewerId,
				PageRequest.of(0, limit));
		List<SearchHit> hits = page.getContent()
			.stream()
			.map(c -> new SearchHit(type(), c.id(), c.name(), SearchHit.excerpt(c.description()),
					"/api/v1/communities/" + c.slug(), c.technologies().stream().map(TechnologyView::name).limit(5).toList()))
			.toList();
		return new SearchResults(page.getTotalElements(), hits);
	}

}
