package com.novacore.qa.application;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.novacore.qa.application.QaViews.QuestionSummary;
import com.novacore.qa.domain.QuestionRepository;
import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Questions dans la recherche générale ; les étiquettes les plus utilisées servent de suggestions. */
@Component
@Transactional(readOnly = true)
class QuestionSearchProvider implements SearchProvider {

	private final QuestionService questions;

	private final QuestionRepository repository;

	QuestionSearchProvider(QuestionService questions, QuestionRepository repository) {
		this.questions = questions;
		this.repository = repository;
	}

	@Override
	public String type() {
		return "QUESTION";
	}

	@Override
	public int order() {
		return 30;
	}

	@Override
	public SearchResults search(String term, UUID viewerId, int limit) {
		Page<QuestionSummary> page = questions.search(null, null, null, null, false, term, PageRequest.of(0, limit));
		List<SearchHit> hits = page.getContent()
			.stream()
			.map(q -> new SearchHit(type(), q.id(), q.title(), SearchHit.excerpt(q.excerpt()), "/api/v1/questions/" + q.id(),
					q.tags()))
			.toList();
		return new SearchResults(page.getTotalElements(), hits);
	}

	@Override
	public List<String> suggest(String prefix, int limit) {
		// Les étiquettes sont normalisées : on ne garde que les caractères qu'elles peuvent contenir.
		String clean = prefix.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.+#-]", "");
		return clean.isEmpty() ? List.of() : repository.popularTags(clean, limit);
	}

}
