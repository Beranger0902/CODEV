package com.novacore.profile.application;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.catalog.DomainView;
import com.novacore.catalog.TechnologyView;
import com.novacore.identity.AccountSummary;
import com.novacore.profile.application.ProfileSections.Sections;
import com.novacore.profile.application.ProfileViews.CertificationView;
import com.novacore.profile.application.ProfileViews.CodevProjectRef;
import com.novacore.profile.application.ProfileViews.ContributionView;
import com.novacore.profile.application.ProfileViews.EducationView;
import com.novacore.profile.application.ProfileViews.ExperienceView;
import com.novacore.profile.application.ProfileViews.LinkView;
import com.novacore.profile.application.ProfileViews.Location;
import com.novacore.profile.application.ProfileViews.PortfolioItemView;
import com.novacore.profile.application.ProfileViews.ProfileDetail;
import com.novacore.profile.application.ProfileViews.SkillView;
import com.novacore.profile.domain.Certification;
import com.novacore.profile.domain.Education;
import com.novacore.profile.domain.Experience;
import com.novacore.profile.domain.PortfolioItem;
import com.novacore.profile.domain.Profile;
import com.novacore.project.ProjectContribution;
import org.springframework.stereotype.Component;

/**
 * Transforme un {@link Profile} en vue API, en résolvant technologies et domaines via le référentiel
 * et en masquant la localisation lorsque le profil ne l'autorise pas pour le spectateur.
 */
@Component
class ProfileAssembler {

	private final Catalog catalog;

	ProfileAssembler(Catalog catalog) {
		this.catalog = catalog;
	}

	ProfileDetail toDetail(Profile profile, AccountSummary account, Sections sections, boolean own) {
		List<PortfolioItem> items = sections.portfolio();
		List<ProjectContribution> contributions = sections.visibleContributions();
		Set<UUID> techIds = new LinkedHashSet<>();
		profile.getSkills().forEach(skill -> techIds.add(skill.getTechnologyId()));
		Map<UUID, TechnologyView> techById = technologies(techIds, items, contributions);

		List<SkillView> skills = profile.getSkills()
			.stream()
			.map(skill -> {
				TechnologyView tech = techById.get(skill.getTechnologyId());
				return tech == null ? null : new SkillView(tech, skill.getLevel().name());
			})
			.filter(Objects::nonNull)
			.toList();

		List<DomainView> domains = catalog.domains(profile.getDomainIds());

		List<LinkView> links = profile.getLinks()
			.stream()
			.map(link -> new LinkView(link.getId(), link.getType().name(), link.getUrl(), link.getDisplayOrder()))
			.toList();

		// La localisation n'est incluse que pour le propriétaire, ou si elle est marquée visible.
		Location location = (own || profile.isLocationVisible())
				? new Location(profile.getCountryCode(), profile.getCity(), profile.getTimezone()) : null;

		return new ProfileDetail(profile.getUserId(), account.username(), account.displayName(),
				avatarUrl(account.username(), profile), profile.getHeadline(), profile.getBio(), location,
				name(profile.getExperienceLevel()), profile.getAvailability().name(), profile.isOpenToMentoring(),
				profile.getLearningGoals(), profile.getCollaborationPreferences(), profile.getVisibility().name(),
				profile.isLocationVisible(), skills, domains, links, experiences(sections.experiences()),
				education(sections.education()), certifications(sections.certifications(), sections.today()),
				portfolio(items, contributions, techById), contributions(contributions, techById),
				Badges.earned(sections.qaStats(), sections.allContributions()), own);
	}

	/** Adresse relative ; le paramètre de version invalide les caches quand la photo change. */
	static String avatarUrl(String username, Profile profile) {
		return profile.getAvatarUpdatedAt() == null ? null
				: "/api/v1/profiles/" + username + "/avatar?v=" + profile.getAvatarUpdatedAt().getEpochSecond();
	}

	static List<EducationView> education(List<Education> items) {
		return items.stream()
			.map(e -> new EducationView(e.getId(), e.getSchool(), e.getDegree(), e.getFieldOfStudy(), e.getStartedOn(),
					e.getEndedOn(), e.getStartedOn() != null && e.getEndedOn() == null, e.getDescription()))
			.toList();
	}

	static List<ExperienceView> experiences(List<Experience> items) {
		return items.stream()
			.map(e -> new ExperienceView(e.getId(), e.getTitle(), e.getOrganization(), e.getLocation(),
					e.getEmploymentType().name(), e.getStartedOn(), e.getEndedOn(), e.isCurrent(), e.getDescription()))
			.toList();
	}

	static List<CertificationView> certifications(List<Certification> items, LocalDate today) {
		return items.stream()
			.map(c -> new CertificationView(c.getId(), c.getName(), c.getIssuer(), c.getIssuedOn(), c.getExpiresOn(),
					c.isExpired(today), c.getCredentialId(), c.getCredentialUrl(), false))
			.toList();
	}

	List<PortfolioItemView> portfolio(List<PortfolioItem> items, List<ProjectContribution> contributions) {
		return portfolio(items, contributions, technologies(Set.of(), items, contributions));
	}

	/**
	 * Une réalisation rattachée à un projet CODEV n'est « vérifiée » que si le membre en fait toujours
	 * partie et que le spectateur peut voir ce projet (sinon on ne révèle rien du projet).
	 */
	private static List<PortfolioItemView> portfolio(List<PortfolioItem> items,
			List<ProjectContribution> contributions, Map<UUID, TechnologyView> techById) {
		Map<UUID, ProjectContribution> byProject = contributions.stream()
			.collect(Collectors.toMap(ProjectContribution::projectId, Function.identity()));
		return items.stream().map(item -> {
			ProjectContribution linked = item.getCodevProjectId() != null ? byProject.get(item.getCodevProjectId())
					: null;
			CodevProjectRef ref = linked != null ? new CodevProjectRef(linked.projectId(), linked.name()) : null;
			return new PortfolioItemView(item.getId(), item.getTitle(), item.getKind().name(), item.getDescription(),
					item.getRole(), item.getRepoUrl(), item.getDemoUrl(), item.getStartedOn(), item.getEndedOn(),
					item.isOngoing(), resolve(item.getTechnologyIds(), techById), ref, linked != null,
					item.getDisplayOrder());
		}).toList();
	}

	private static List<ContributionView> contributions(List<ProjectContribution> contributions,
			Map<UUID, TechnologyView> techById) {
		return contributions.stream()
			.map(c -> new ContributionView(c.projectId(), c.name(), c.status(), c.role(), c.joinedAt(),
					resolve(c.technologyIds(), techById), c.completedTasks()))
			.toList();
	}

	/** Un seul appel au référentiel pour toutes les technologies affichées sur la page. */
	private Map<UUID, TechnologyView> technologies(Set<UUID> base, List<PortfolioItem> items,
			List<ProjectContribution> contributions) {
		Set<UUID> ids = new LinkedHashSet<>(base);
		items.forEach(item -> ids.addAll(item.getTechnologyIds()));
		contributions.forEach(c -> ids.addAll(c.technologyIds()));
		if (ids.isEmpty()) {
			return Map.of();
		}
		return catalog.technologies(ids)
			.stream()
			.collect(Collectors.toMap(TechnologyView::id, Function.identity()));
	}

	private static List<TechnologyView> resolve(Collection<UUID> ids, Map<UUID, TechnologyView> techById) {
		return ids.stream().map(techById::get).filter(Objects::nonNull).toList();
	}

	private static String name(Enum<?> value) {
		return value == null ? null : value.name();
	}

}
