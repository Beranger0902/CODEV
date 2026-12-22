package com.novacore.profile.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.novacore.profile.application.ProfileInputs.CertificationInput;
import com.novacore.profile.application.ProfileInputs.EducationInput;
import com.novacore.profile.application.ProfileInputs.ExperienceInput;
import com.novacore.profile.application.ProfileViews.CertificationView;
import com.novacore.profile.application.ProfileViews.EducationView;
import com.novacore.profile.application.ProfileViews.ExperienceView;
import com.novacore.profile.domain.Certification;
import com.novacore.profile.domain.CertificationRepository;
import com.novacore.profile.domain.Education;
import com.novacore.profile.domain.EducationRepository;
import com.novacore.profile.domain.EmploymentType;
import com.novacore.profile.domain.Experience;
import com.novacore.profile.domain.ExperienceRepository;
import com.novacore.profile.domain.Profile;
import com.novacore.profile.domain.ProfileRepository;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Parcours facultatif du profil : formation, expériences professionnelles et certifications déclarées.
 * Chaque liste est remplacée en bloc, dans l'ordre fourni (comme les compétences et les liens).
 */
@Service
@Transactional
public class CareerService {

	private final ProfileRepository profiles;

	private final EducationRepository education;

	private final ExperienceRepository experiences;

	private final CertificationRepository certifications;

	private final Clock clock;

	CareerService(ProfileRepository profiles, EducationRepository education, ExperienceRepository experiences,
			CertificationRepository certifications, Clock clock) {
		this.profiles = profiles;
		this.education = education;
		this.experiences = experiences;
		this.certifications = certifications;
		this.clock = clock;
	}

	public List<EducationView> replaceEducation(UUID userId, List<EducationInput> inputs) {
		List<EducationInput> list = inputs == null ? List.of() : inputs;
		CareerRules.checkCount(list.size(), CareerRules.MAX_EDUCATION, "TOO_MANY_EDUCATION", "formations");
		LocalDate today = LocalDate.now(clock);
		Profile profile = getOrCreate(userId);
		List<Education> items = new ArrayList<>();
		int order = 0;
		for (EducationInput in : list) {
			PortfolioRules.checkDates(in.startedOn(), in.endedOn(), today);
			items.add(new Education(profile.getId(),
					CareerRules.requireText(in.school(), 120, "INVALID_EDUCATION", "L'établissement"),
					CareerRules.optionalText(in.degree(), 120, "INVALID_EDUCATION", "Le diplôme"),
					CareerRules.optionalText(in.fieldOfStudy(), 120, "INVALID_EDUCATION", "Le domaine d'études"),
					in.startedOn(), in.endedOn(),
					CareerRules.optionalText(in.description(), 1000, "INVALID_EDUCATION", "La description"), order++));
		}
		education.deleteAllOf(profile.getId());
		return ProfileAssembler.education(education.saveAll(items));
	}

	public List<ExperienceView> replaceExperiences(UUID userId, List<ExperienceInput> inputs) {
		List<ExperienceInput> list = inputs == null ? List.of() : inputs;
		CareerRules.checkCount(list.size(), CareerRules.MAX_EXPERIENCES, "TOO_MANY_EXPERIENCES", "expériences");
		LocalDate today = LocalDate.now(clock);
		Profile profile = getOrCreate(userId);
		List<Experience> items = new ArrayList<>();
		int order = 0;
		for (ExperienceInput in : list) {
			CareerRules.checkExperienceDates(in.startedOn(), in.endedOn(), today);
			items.add(new Experience(profile.getId(),
					CareerRules.requireText(in.title(), 120, "INVALID_EXPERIENCE", "L'intitulé du poste"),
					CareerRules.requireText(in.organization(), 120, "INVALID_EXPERIENCE", "L'organisation"),
					CareerRules.optionalText(in.location(), 120, "INVALID_EXPERIENCE", "Le lieu"),
					parseEmploymentType(in.employmentType()), in.startedOn(), in.endedOn(),
					CareerRules.optionalText(in.description(), 2000, "INVALID_EXPERIENCE", "La description"), order++));
		}
		experiences.deleteAllOf(profile.getId());
		return ProfileAssembler.experiences(experiences.saveAll(items));
	}

	public List<CertificationView> replaceCertifications(UUID userId, List<CertificationInput> inputs) {
		List<CertificationInput> list = inputs == null ? List.of() : inputs;
		CareerRules.checkCount(list.size(), CareerRules.MAX_CERTIFICATIONS, "TOO_MANY_CERTIFICATIONS", "certifications");
		LocalDate today = LocalDate.now(clock);
		Profile profile = getOrCreate(userId);
		List<Certification> items = new ArrayList<>();
		int order = 0;
		for (CertificationInput in : list) {
			CareerRules.checkCertificationDates(in.issuedOn(), in.expiresOn(), today);
			items.add(new Certification(profile.getId(),
					CareerRules.requireText(in.name(), 150, "INVALID_CERTIFICATION", "Le nom de la certification"),
					CareerRules.requireText(in.issuer(), 120, "INVALID_CERTIFICATION", "L'organisme"),
					in.issuedOn(), in.expiresOn(),
					CareerRules.optionalText(in.credentialId(), 100, "INVALID_CERTIFICATION", "L'identifiant"),
					PortfolioRules.httpUrlOrNull(in.credentialUrl()), order++));
		}
		certifications.deleteAllOf(profile.getId());
		return ProfileAssembler.certifications(certifications.saveAll(items), today);
	}

	private Profile getOrCreate(UUID userId) {
		return profiles.findByUserId(userId).orElseGet(() -> profiles.save(Profile.createFor(userId)));
	}

	private static EmploymentType parseEmploymentType(String value) {
		if (value == null || value.isBlank()) {
			return EmploymentType.FULL_TIME;
		}
		try {
			return EmploymentType.valueOf(value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.badRequest("INVALID_EMPLOYMENT_TYPE", "Type de contrat invalide : " + value);
		}
	}

}
