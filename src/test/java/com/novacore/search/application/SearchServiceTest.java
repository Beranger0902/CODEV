package com.novacore.search.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import com.novacore.shared.error.ApiException;
import org.junit.jupiter.api.Test;

class SearchServiceTest {

	private final SearchService service = new SearchService(List.of(
			provider("TECHNOLOGY", 50, List.of("Java", "JavaScript")),
			provider("PROFILE", 10, List.of()),
			provider("QUESTION", 30, List.of("java", "javafx"))));

	@Test
	void groupsFollowProviderOrder() {
		var response = service.search("  java   spring ", null, null, 5);
		assertThat(response.query()).isEqualTo("java spring");
		assertThat(response.groups()).extracting(SearchService.SearchGroup::type)
			.containsExactly("PROFILE", "QUESTION", "TECHNOLOGY");
		assertThat(response.total()).isEqualTo(3);
	}

	@Test
	void typesRestrictGroups() {
		var response = service.search("java", Set.of("question"), null, 5);
		assertThat(response.groups()).extracting(SearchService.SearchGroup::type).containsExactly("QUESTION");
	}

	@Test
	void rejectsUnknownTypeAndBadLength() {
		assertThatThrownBy(() -> service.search("java", Set.of("PIZZA"), null, 5)).isInstanceOf(ApiException.class)
			.hasMessageContaining("PIZZA");
		assertThatThrownBy(() -> service.search(" j ", null, null, 5)).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> service.search("x".repeat(101), null, null, 5)).isInstanceOf(ApiException.class);
	}

	@Test
	void suggestionsAreDeduplicatedIgnoringCase() {
		assertThat(service.suggest("ja", 10)).containsExactly("java", "javafx", "JavaScript");
		assertThat(service.suggest("j", 10)).isEmpty();
	}

	@Test
	void excerptIsFlattenedAndShortened() {
		assertThat(SearchHit.excerpt("a\n\n b")).isEqualTo("a b");
		assertThat(SearchHit.excerpt("x".repeat(300))).hasSize(198).endsWith("…");
		assertThat(SearchHit.excerpt("  ")).isNull();
	}

	private static SearchProvider provider(String type, int order, List<String> suggestions) {
		return new SearchProvider() {

			@Override
			public String type() {
				return type;
			}

			@Override
			public int order() {
				return order;
			}

			@Override
			public SearchResults search(String term, UUID viewerId, int limit) {
				return new SearchResults(1, List.of(new SearchHit(type, UUID.randomUUID(), term, null, "/x", List.of())));
			}

			@Override
			public List<String> suggest(String prefix, int limit) {
				return suggestions;
			}

		};
	}

}
