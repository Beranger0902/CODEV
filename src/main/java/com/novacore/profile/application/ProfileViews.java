package com.novacore.profile.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.novacore.catalog.DomainView;
import com.novacore.catalog.TechnologyView;

/**
 * Vues renvoyées par l'API. Les identifiants de technologies et de domaines sont résolus
 * en noms lisibles via le référentiel.
 */
public final class ProfileViews {

	private ProfileViews() {
	}

	public record SkillView(TechnologyView technology, String level) {
	}

	public record LinkView(UUID id, String type, String url, int displayOrder) {
	}

	/**
	 * Le profil distingue quatre natures d'information (catalogue §2) : {@code skills} sont déclarées par le
	 * membre, {@code contributions} sont vérifiées par la plateforme (équipes des projets), {@code badges}
	 * sont attribués selon des critères publics, {@code certifications} sont déclarées et non vérifiées.
	 *
	 * @param own true si le demandeur consulte son propre profil (champs de localisation toujours inclus)
	 * @param avatarUrl adresse relative de la photo, null s'il n'y en a pas
	 * @param location null quand la localisation est masquée pour ce spectateur
	 * @param portfolio réalisations présentées par le membre, dans l'ordre choisi
	 * @param contributions projets CODEV auxquels il participe, visibles par ce spectateur
	 */
	public record ProfileDetail(UUID userId, String username, String displayName, String avatarUrl,
			String headline, String bio, Location location, String experienceLevel, String availability,
			boolean openToMentoring, String learningGoals, String collaborationPreferences, String visibility,
			boolean locationVisible, List<SkillView> skills, List<DomainView> domains, List<LinkView> links,
			List<ExperienceView> experiences, List<EducationView> education,
			List<CertificationView> certifications, List<PortfolioItemView> portfolio,
			List<ContributionView> contributions, List<BadgeView> badges, boolean own) {
	}

	public record EducationView(UUID id, String school, String degree, String fieldOfStudy, LocalDate startedOn,
			LocalDate endedOn, boolean ongoing, String description) {
	}

	public record ExperienceView(UUID id, String title, String organization, String location,
			String employmentType, LocalDate startedOn, LocalDate endedOn, boolean current, String description) {
	}

	/** @param verified toujours false : la plateforme ne vérifie pas les certifications déclarées */
	public record CertificationView(UUID id, String name, String issuer, LocalDate issuedOn, LocalDate expiresOn,
			boolean expired, String credentialId, String credentialUrl, boolean verified) {
	}

	/** Badge communautaire, attribué automatiquement selon un critère public. */
	public record BadgeView(String code, String name, String criteria) {
	}

	/**
	 * Aperçu de son profil tel qu'un type de visiteur le verrait.
	 *
	 * @param visible false si ce visiteur ne verrait pas le profil du tout (il obtiendrait une erreur 404)
	 */
	public record ProfilePreview(String viewer, boolean visible, ProfileDetail profile) {
	}

	public record Location(String countryCode, String city, String timezone) {
	}

	/**
	 * @param codevProject projet CODEV rattaché, null s'il n'y en a pas ou si le spectateur ne peut pas le voir
	 * @param verified true si le membre fait toujours partie du projet CODEV rattaché (vérifié par la plateforme)
	 */
	public record PortfolioItemView(UUID id, String title, String kind, String description, String role,
			String repoUrl, String demoUrl, LocalDate startedOn, LocalDate endedOn, boolean ongoing,
			List<TechnologyView> technologies, CodevProjectRef codevProject, boolean verified, int displayOrder) {
	}

	public record CodevProjectRef(UUID id, String name) {
	}

	/** Participation à un projet CODEV, tirée de l'équipe du projet : rôle et tâches terminées. */
	public record ContributionView(UUID projectId, String name, String status, String role, Instant joinedAt,
			List<TechnologyView> technologies, long completedTasks) {
	}

}
