package com.novacore.profile.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Commandes de mise à jour reçues par le service (valeurs d'énumération en texte, validées ici).
 */
public final class ProfileInputs {

	private ProfileInputs() {
	}

	public record CoreUpdate(String headline, String bio, String countryCode, String city, String timezone,
			String experienceLevel, String availability, boolean openToMentoring, String learningGoals,
			String collaborationPreferences) {
	}

	public record VisibilityUpdate(String visibility, boolean locationVisible) {
	}

	public record SkillInput(UUID technologyId, String level) {
	}

	public record LinkInput(String type, String url, int displayOrder) {
	}

	public record SkillsUpdate(List<SkillInput> skills) {
	}

	public record DomainsUpdate(List<UUID> domainIds) {
	}

	public record LinksUpdate(List<LinkInput> links) {
	}

	public record PortfolioInput(String title, String kind, String description, String role, String repoUrl,
			String demoUrl, LocalDate startedOn, LocalDate endedOn, List<UUID> technologyIds, UUID codevProjectId) {
	}

	public record EducationInput(String school, String degree, String fieldOfStudy, LocalDate startedOn,
			LocalDate endedOn, String description) {
	}

	public record ExperienceInput(String title, String organization, String location, String employmentType,
			LocalDate startedOn, LocalDate endedOn, String description) {
	}

	public record CertificationInput(String name, String issuer, LocalDate issuedOn, LocalDate expiresOn,
			String credentialId, String credentialUrl) {
	}

}
