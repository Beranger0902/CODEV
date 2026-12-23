package com.novacore.catalog.application;

import java.util.List;
import java.util.UUID;

import com.novacore.catalog.TechnologyView;
import com.novacore.catalog.domain.Technology;
import com.novacore.catalog.domain.TechnologyRepository;
import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Technologies du référentiel : résultats de recherche et premières suggestions de mots-clés. */
@Component
@Transactional(readOnly = true)
class TechnologySearchProvider implements SearchProvider {

	private final CatalogService catalog;

	private final TechnologyRepository technologies;

	TechnologySearchProvider(CatalogService catalog, TechnologyRepository technologies) {
		this.catalog = catalog;
		this.technologies = technologies;
	}

	@Override
	public String type() {
		return "TECHNOLOGY";
	}

	@Override
	public int order() {
		return 50;
	}

	@Override
	public SearchResults search(String term, UUID viewerId, int limit) {
		Page<TechnologyView> page = catalog.listTechnologies(null, term, PageRequest.of(0, limit, Sort.by("name")));
		List<SearchHit> hits = page.getContent()
			.stream()
			.map(t -> new SearchHit(type(), t.id(), t.name(), null, "/api/v1/catalog/technologies?search=" + t.slug(),
					List.of(t.kind())))
			.toList();
		return new SearchResults(page.getTotalElements(), hits);
	}

	@Override
	public List<String> suggest(String prefix, int limit) {
		return technologies.findByActiveTrueAndNameStartingWithIgnoreCaseOrderByNameAsc(prefix, PageRequest.of(0, limit))
			.stream()
			.map(Technology::getName)
			.toList();
	}

}
