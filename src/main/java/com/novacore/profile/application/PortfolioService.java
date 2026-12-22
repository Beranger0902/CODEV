package com.novacore.profile.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.profile.application.ProfileInputs.PortfolioInput;
import com.novacore.profile.application.ProfileViews.PortfolioItemView;
import com.novacore.profile.domain.PortfolioItem;
import com.novacore.profile.domain.PortfolioItemRepository;
import com.novacore.profile.domain.PortfolioKind;
import com.novacore.profile.domain.Profile;
import com.novacore.profile.domain.ProfileRepository;
import com.novacore.project.Projects;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Portfolio de son propre profil : réalisations libres, éventuellement rattachées à un projet CODEV
 * dont on est membre (elles apparaissent alors comme « vérifiées »).
 */
@Service
@Transactional
public class PortfolioService {

	private final ProfileRepository profiles;

	private final PortfolioItemRepository items;

	private final Catalog catalog;

	private final Projects projects;

	private final ProfileAssembler assembler;

	private final Clock clock;

	PortfolioService(ProfileRepository profiles, PortfolioItemRepository items, Catalog catalog, Projects projects,
			ProfileAssembler assembler, Clock clock) {
		this.profiles = profiles;
		this.items = items;
		this.catalog = catalog;
		this.projects = projects;
		this.assembler = assembler;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<PortfolioItemView> list(UUID userId) {
		return profiles.findByUserId(userId).map(p -> views(p, userId)).orElse(List.of());
	}

	public PortfolioItemView add(UUID userId, PortfolioInput input) {
		Profile profile = getOrCreate(userId);
		long count = items.countByProfileId(profile.getId());
		if (count >= PortfolioRules.MAX_ITEMS) {
			throw ApiException.badRequest("TOO_MANY_PORTFOLIO_ITEMS",
					"Pas plus de " + PortfolioRules.MAX_ITEMS + " réalisations dans le portfolio.");
		}
		PortfolioItem item = PortfolioItem.create(profile.getId(), (int) count);
		apply(item, profile, userId, input);
		items.saveAndFlush(item);
		return view(item, userId);
	}

	public PortfolioItemView update(UUID userId, UUID itemId, PortfolioInput input) {
		Profile profile = getOrCreate(userId);
		PortfolioItem item = load(profile, itemId);
		apply(item, profile, userId, input);
		items.flush();
		return view(item, userId);
	}

	public void delete(UUID userId, UUID itemId) {
		Profile profile = getOrCreate(userId);
		items.delete(load(profile, itemId));
		items.flush();
		// Referme les trous laissés dans l'ordre d'affichage.
		List<PortfolioItem> remaining = items.findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(profile.getId());
		for (int i = 0; i < remaining.size(); i++) {
			remaining.get(i).moveTo(i);
		}
	}

	public List<PortfolioItemView> reorder(UUID userId, List<UUID> itemIds) {
		Profile profile = getOrCreate(userId);
		List<PortfolioItem> current = items.findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(profile.getId());
		PortfolioRules.checkOrder(itemIds, current.stream().map(PortfolioItem::getId).toList());
		Map<UUID, PortfolioItem> byId = current.stream()
			.collect(Collectors.toMap(PortfolioItem::getId, Function.identity()));
		for (int i = 0; i < itemIds.size(); i++) {
			byId.get(itemIds.get(i)).moveTo(i);
		}
		items.flush();
		return views(profile, userId);
	}

	private void apply(PortfolioItem item, Profile profile, UUID userId, PortfolioInput input) {
		if (!StringUtils.hasText(input.title())) {
			throw ApiException.badRequest("INVALID_TITLE", "Le titre de la réalisation est obligatoire.");
		}
		PortfolioKind kind = parseKind(input.kind());
		LocalDate today = LocalDate.now(clock);
		PortfolioRules.checkDates(input.startedOn(), input.endedOn(), today);
		List<UUID> technologyIds = PortfolioRules.distinctTechnologies(input.technologyIds());
		if (!technologyIds.isEmpty() && catalog.existingTechnologyIds(technologyIds).size() != technologyIds.size()) {
			throw ApiException.badRequest("UNKNOWN_TECHNOLOGY", "Une ou plusieurs technologies sont inconnues.");
		}
		UUID codevProjectId = input.codevProjectId();
		if (codevProjectId != null && !codevProjectId.equals(item.getCodevProjectId())) {
			checkLinkable(profile, item, userId, codevProjectId);
		}
		item.update(input.title().trim(), kind, trimToNull(input.description()), trimToNull(input.role()),
				PortfolioRules.httpUrlOrNull(input.repoUrl()), PortfolioRules.httpUrlOrNull(input.demoUrl()),
				input.startedOn(), input.endedOn(), codevProjectId);
		item.replaceTechnologies(technologyIds);
	}

	/** On ne rattache qu'un projet dont on est membre, et une seule fois par portfolio. */
	private void checkLinkable(Profile profile, PortfolioItem item, UUID userId, UUID codevProjectId) {
		if (!projects.isMember(codevProjectId, userId)) {
			throw ApiException.badRequest("PROJECT_NOT_LINKABLE",
					"Vous ne pouvez rattacher qu'un projet CODEV dont vous êtes membre.");
		}
		boolean alreadyLinked = items.findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(profile.getId())
			.stream()
			.anyMatch(other -> !other.getId().equals(item.getId())
					&& codevProjectId.equals(other.getCodevProjectId()));
		if (alreadyLinked) {
			throw ApiException.conflict("PROJECT_ALREADY_IN_PORTFOLIO",
					"Ce projet CODEV figure déjà dans votre portfolio.");
		}
	}

	private List<PortfolioItemView> views(Profile profile, UUID userId) {
		return assembler.portfolio(items.findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(profile.getId()),
				projects.contributionsOf(userId, userId));
	}

	private PortfolioItemView view(PortfolioItem item, UUID userId) {
		return assembler.portfolio(List.of(item), projects.contributionsOf(userId, userId)).getFirst();
	}

	private PortfolioItem load(Profile profile, UUID itemId) {
		// Une réalisation d'un autre membre est traitée comme introuvable.
		return items.findByIdAndProfileId(itemId, profile.getId())
			.orElseThrow(() -> ApiException.notFound("PORTFOLIO_ITEM_NOT_FOUND", "Réalisation introuvable."));
	}

	private Profile getOrCreate(UUID userId) {
		return profiles.findByUserId(userId).orElseGet(() -> profiles.save(Profile.createFor(userId)));
	}

	private static PortfolioKind parseKind(String value) {
		try {
			return PortfolioKind.valueOf(value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException | NullPointerException ex) {
			throw ApiException.badRequest("INVALID_PORTFOLIO_KIND", "Type de réalisation invalide : " + value);
		}
	}

	private static String trimToNull(String value) {
		return StringUtils.hasText(value) ? value.trim() : null;
	}

}
