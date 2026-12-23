package com.novacore.project.application;

import java.util.List;
import java.util.UUID;

import com.novacore.catalog.TechnologyView;
import com.novacore.project.application.ProjectViews.ProjectSummary;
import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/** Projets publics et non masqués, dans la recherche générale. */
@Component
class ProjectSearchProvider implements SearchProvider {

	private final ProjectService projects;

	ProjectSearchProvider(ProjectService projects) {
		this.projects = projects;
	}

	@Override
	public String type() {
		return "PROJECT";
	}

	@Override
	public int order() {
		return 20;
	}

	@Override
	public SearchResults search(String term, UUID viewerId, int limit) {
		Page<ProjectSummary> page = projects.discover(null, null, null, term, PageRequest.of(0, limit));
		List<SearchHit> hits = page.getContent()
			.stream()
			.map(p -> new SearchHit(type(), p.id(), p.name(), SearchHit.excerpt(p.problem()), "/api/v1/projects/" + p.id(),
					p.technologies().stream().map(TechnologyView::name).limit(5).toList()))
			.toList();
		return new SearchResults(page.getTotalElements(), hits);
	}

}
