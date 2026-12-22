package com.novacore.profile.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

final class ProfileDtos {

	private ProfileDtos() {
	}

	record CoreRequest(
			@Size(max = 120, message = "Le titre est trop long (120 caractères maximum).") String headline,
			@Size(max = 2000, message = "La biographie est trop longue (2000 caractères maximum).") String bio,
			@Size(max = 2) String countryCode,
			@Size(max = 80) String city,
			@Size(max = 40) String timezone,
			String experienceLevel,
			String availability,
			boolean openToMentoring,
			@Size(max = 1000) String learningGoals,
			@Size(max = 1000) String collaborationPreferences) {
	}

	record VisibilityRequest(@NotBlank(message = "La visibilité est obligatoire.") String visibility,
			boolean locationVisible) {
	}

	record SkillRequest(@NotNull(message = "L'identifiant de technologie est obligatoire.") UUID technologyId,
			@NotBlank(message = "Le niveau est obligatoire.") String level) {
	}

	record SkillsRequest(List<@Valid SkillRequest> skills) {
	}

	record DomainsRequest(List<UUID> domainIds) {
	}

	record LinkRequest(@NotBlank(message = "Le type de lien est obligatoire.") String type,
			@NotBlank(message = "L'URL est obligatoire.") @Size(max = 300) String url,
			@PositiveOrZero int displayOrder) {
	}

	record LinksRequest(List<@Valid LinkRequest> links) {
	}

	record PortfolioItemRequest(
			@NotBlank(message = "Le titre est obligatoire.")
			@Size(min = 3, max = 100, message = "Le titre doit faire entre 3 et 100 caractères.") String title,
			@NotBlank(message = "Le type de réalisation est obligatoire.") String kind,
			@Size(max = 2000, message = "La description est trop longue (2000 caractères maximum).") String description,
			@Size(max = 100, message = "Le rôle est trop long (100 caractères maximum).") String role,
			@Size(max = 300) String repoUrl,
			@Size(max = 300) String demoUrl,
			LocalDate startedOn,
			LocalDate endedOn,
			@Size(max = 10, message = "Pas plus de 10 technologies par réalisation.") List<UUID> technologyIds,
			UUID codevProjectId) {
	}

	record PortfolioOrderRequest(@NotNull(message = "La liste ordonnée est obligatoire.") List<UUID> itemIds) {
	}

	record EducationRequest(
			@NotBlank(message = "L'établissement est obligatoire.") @Size(max = 120) String school,
			@Size(max = 120) String degree,
			@Size(max = 120) String fieldOfStudy,
			LocalDate startedOn,
			LocalDate endedOn,
			@Size(max = 1000) String description) {
	}

	record EducationListRequest(
			@Size(max = 20, message = "Pas plus de 20 formations.") List<@Valid EducationRequest> education) {
	}

	record ExperienceRequest(
			@NotBlank(message = "L'intitulé du poste est obligatoire.") @Size(max = 120) String title,
			@NotBlank(message = "L'organisation est obligatoire.") @Size(max = 120) String organization,
			@Size(max = 120) String location,
			String employmentType,
			@NotNull(message = "La date de début est obligatoire.") LocalDate startedOn,
			LocalDate endedOn,
			@Size(max = 2000) String description) {
	}

	record ExperienceListRequest(
			@Size(max = 30, message = "Pas plus de 30 expériences.") List<@Valid ExperienceRequest> experiences) {
	}

	record CertificationRequest(
			@NotBlank(message = "Le nom de la certification est obligatoire.") @Size(max = 150) String name,
			@NotBlank(message = "L'organisme est obligatoire.") @Size(max = 120) String issuer,
			LocalDate issuedOn,
			LocalDate expiresOn,
			@Size(max = 100) String credentialId,
			@Size(max = 300) String credentialUrl) {
	}

	record CertificationListRequest(
			@Size(max = 30, message = "Pas plus de 30 certifications.") List<@Valid CertificationRequest> certifications) {
	}

	record AvatarResponse(String avatarUrl) {
	}

}
