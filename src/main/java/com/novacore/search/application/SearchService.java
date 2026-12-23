package com.novacore.search.application;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Recherche générale : interroge chaque fournisseur et regroupe les résultats par type. */
@Service
public class SearchService {

	static final int MIN_LENGTH = 2;

	static final int MAX_LENGTH = 100;

	private final List<SearchProvider> providers;

	SearchService(List<SearchProvider> providers) {
		this.providers = providers.stream().sorted(Comparator.comparingInt(SearchProvider::order)).toList();
	}

	public SearchResponse search(String query, Set<String> types, UUID viewerId, int limit) {
		String term = clean(query);
		int perType = Math.clamp(limit, 1, 20);
		Set<String> wanted = types == null ? Set.of()
				: types.stream().map(t -> t.trim().toUpperCase(Locale.ROOT)).filter(StringUtils::hasText)
					.collect(Collectors.toSet());
		Set<String> known = providers.stream().map(SearchProvider::type).collect(Collectors.toSet());
		wanted.stream().filter(t -> !known.contains(t)).findFirst().ifPresent(t -> {
			throw ApiException.badRequest("INVALID_TYPE", "Type de résultat inconnu : " + t + " (attendus : " + known + ").");
		});
		List<SearchGroup> groups = providers.stream()
			.filter(p -> wanted.isEmpty() || wanted.contains(p.type()))
			.map(p -> {
				SearchProvider.SearchResults results = p.search(term, viewerId, perType);
				return new SearchGroup(p.type(), results.total(), results.hits());
			})
			.toList();
		return new SearchResponse(term, groups.stream().mapToLong(SearchGroup::total).sum(), groups);
	}

	/** Suggestions dédoublonnées (sans tenir compte de la casse), dans l'ordre des fournisseurs. */
	public List<String> suggest(String prefix, int limit) {
		if (!StringUtils.hasText(prefix) || prefix.strip().length() < MIN_LENGTH) {
			return List.of();
		}
		String clean = prefix.strip();
		if (clean.length() > MAX_LENGTH) {
			clean = clean.substring(0, MAX_LENGTH);
		}
		int max = Math.clamp(limit, 1, 20);
		Map<String, String> unique = new LinkedHashMap<>();
		for (SearchProvider provider : providers) {
			for (String word : provider.suggest(clean, max)) {
				unique.putIfAbsent(word.toLowerCase(Locale.ROOT), word);
			}
		}
		return unique.values().stream().limit(max).toList();
	}

	static String clean(String query) {
		String term = query == null ? "" : query.strip().replaceAll("\\s+", " ");
		if (term.length() < MIN_LENGTH) {
			throw ApiException.badRequest("QUERY_TOO_SHORT",
					"La recherche doit contenir au moins " + MIN_LENGTH + " caractères.");
		}
		if (term.length() > MAX_LENGTH) {
			throw ApiException.badRequest("QUERY_TOO_LONG",
					"La recherche ne peut pas dépasser " + MAX_LENGTH + " caractères.");
		}
		return term;
	}

	public record SearchGroup(String type, long total, List<SearchHit> hits) {
	}

	public record SearchResponse(String query, long total, List<SearchGroup> groups) {
	}

}
