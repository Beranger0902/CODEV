package com.novacore.profile.application;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.catalog.TechnologyView;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.profile.application.ProfileViews.SkillView;
import com.novacore.profile.domain.Availability;
import com.novacore.profile.domain.ExperienceLevel;
import com.novacore.profile.domain.Profile;
import com.novacore.profile.domain.ProfileRepository;
import com.novacore.profile.domain.SkillLevel;
import com.novacore.search.SearchHit;
import com.novacore.search.SearchProvider;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Recherche de profils par compétences, disponibilité, niveau, pays, domaine et texte (catalogue §8),
 * dans le respect de la visibilité de chaque profil. Participe aussi à la recherche générale.
 */
@Service
@Transactional(readOnly = true)
public class ProfileSearchService implements SearchProvider {

	/** Valeur sentinelle pour les listes vides (une clause {@code in ()} est invalide). */
	private static final UUID NONE = new UUID(0, 0);

	private static final int MAX_SKILLS = 10;

	private final ProfileRepository profiles;

	private final Accounts accounts;

	private final Catalog catalog;

	ProfileSearchService(ProfileRepository profiles, Accounts accounts, Catalog catalog) {
		this.profiles = profiles;
		this.accounts = accounts;
		this.catalog = catalog;
	}

	public Page<ProfileCard> search(ProfileQuery query, UUID viewerId, Pageable pageable) {
		Set<UUID> skills = query.skillIds() == null ? Set.of() : new LinkedHashSet<>(query.skillIds());
		if (skills.size() > MAX_SKILLS) {
			throw ApiException.badRequest("TOO_MANY_SKILLS", "Pas plus de " + MAX_SKILLS + " compétences à la fois.");
		}
		SkillLevel minLevel = parse(SkillLevel.class, query.minLevel(), "INVALID_SKILL_LEVEL");
		List<SkillLevel> levels = Arrays.stream(SkillLevel.values())
			.filter(l -> minLevel == null || l.compareTo(minLevel) >= 0)
			.toList();
		Set<Availability> availabilities = query.availabilities() == null ? Set.of()
				: query.availabilities().stream().filter(StringUtils::hasText)
					.flatMap(v -> Arrays.stream(v.split(",")))
					.map(v -> parse(Availability.class, v, "INVALID_AVAILABILITY"))
					.collect(Collectors.toSet());
		ExperienceLevel level = parse(ExperienceLevel.class, query.experienceLevel(), "INVALID_EXPERIENCE_LEVEL");
		String country = StringUtils.hasText(query.country()) ? query.country().trim().toUpperCase(Locale.ROOT) : null;
		String term = StringUtils.hasText(query.text()) ? query.text().strip() : "";

		Set<UUID> excluded = new HashSet<>(accounts.unavailableIds());
		excluded.add(NONE);
		List<UUID> nameMatches = term.isEmpty() ? List.of(NONE) : withSentinel(accounts.searchActive(term, 500));

		Page<Profile> page = profiles.search(viewerId != null, excluded, skills.size(),
				skills.isEmpty() ? List.of(NONE) : skills, levels, !availabilities.isEmpty(),
				availabilities.isEmpty() ? List.of(Availability.NOT_SPECIFIED) : availabilities, level, country,
				query.mentoring(), query.domainId(), term, nameMatches, pageable);
		return toCards(page);
	}

	// --- recherche générale ---

	@Override
	public String type() {
		return "PROFILE";
	}

	@Override
	public int order() {
		return 10;
	}

	@Override
	public SearchResults search(String term, UUID viewerId, int limit) {
		Page<ProfileCard> page = search(new ProfileQuery(null, null, null, null, null, false, null, term), viewerId,
				PageRequest.of(0, limit));
		List<SearchHit> hits = page.getContent()
			.stream()
			.map(c -> new SearchHit(type(), c.userId(), c.displayName() + " (@" + c.username() + ")",
					SearchHit.excerpt(c.headline()), "/api/v1/profiles/" + c.username(),
					c.skills().stream().map(s -> s.technology().name()).limit(5).toList()))
			.toList();
		return new SearchResults(page.getTotalElements(), hits);
	}

	// --- interne ---

	private Page<ProfileCard> toCards(Page<Profile> page) {
		Set<UUID> techIds = page.getContent()
			.stream()
			.flatMap(p -> p.getSkills().stream().map(s -> s.getTechnologyId()))
			.collect(Collectors.toSet());
		Map<UUID, TechnologyView> techs = catalog.technologies(techIds)
			.stream()
			.collect(Collectors.toMap(TechnologyView::id, Function.identity()));
		List<ProfileCard> cards = page.getContent().stream().map(p -> card(p, techs)).filter(Objects::nonNull).toList();
		return new PageImpl<>(cards, page.getPageable(), page.getTotalElements());
	}

	private ProfileCard card(Profile profile, Map<UUID, TechnologyView> techs) {
		AccountSummary account = accounts.findById(profile.getUserId()).filter(AccountSummary::active).orElse(null);
		if (account == null) {
			return null;
		}
		List<SkillView> skills = profile.getSkills()
			.stream()
			.sorted((a, b) -> b.getLevel().compareTo(a.getLevel()))
			.map(s -> techs.get(s.getTechnologyId()) == null ? null
					: new SkillView(techs.get(s.getTechnologyId()), s.getLevel().name()))
			.filter(Objects::nonNull)
			.toList();
		boolean located = profile.isLocationVisible();
		return new ProfileCard(account.id(), account.username(), account.displayName(),
				ProfileAssembler.avatarUrl(account.username(), profile), profile.getHeadline(),
				located ? profile.getCountryCode() : null, located ? profile.getCity() : null,
				profile.getExperienceLevel() == null ? null : profile.getExperienceLevel().name(),
				profile.getAvailability().name(), profile.isOpenToMentoring(), skills);
	}

	private static List<UUID> withSentinel(Collection<UUID> ids) {
		return ids.isEmpty() ? List.of(NONE) : List.copyOf(ids);
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String value, String code) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		try {
			return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.badRequest(code, "Valeur invalide : " + value);
		}
	}

	/**
	 * Critères de recherche ; tous facultatifs.
	 *
	 * @param skillIds compétences exigées (toutes)
	 * @param minLevel niveau minimal pour ces compétences
	 * @param availabilities disponibilités acceptées (l'une d'elles)
	 */
	public record ProfileQuery(Collection<UUID> skillIds, String minLevel, Collection<String> availabilities,
			String experienceLevel, String country, boolean mentoring, UUID domainId, String text) {
	}

	public record ProfileCard(UUID userId, String username, String displayName, String avatarUrl, String headline,
			String countryCode, String city, String experienceLevel, String availability, boolean openToMentoring,
			List<SkillView> skills) {
	}

}
