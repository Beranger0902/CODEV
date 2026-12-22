package com.novacore.profile.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.novacore.profile.domain.Certification;
import com.novacore.profile.domain.CertificationRepository;
import com.novacore.profile.domain.Education;
import com.novacore.profile.domain.EducationRepository;
import com.novacore.profile.domain.Experience;
import com.novacore.profile.domain.ExperienceRepository;
import com.novacore.profile.domain.PortfolioItem;
import com.novacore.profile.domain.PortfolioItemRepository;
import com.novacore.profile.domain.Profile;
import com.novacore.project.ProjectContribution;
import com.novacore.project.Projects;
import com.novacore.qa.QaActivity;
import com.novacore.qa.QaActivity.QaStats;
import org.springframework.stereotype.Component;

/** Charge les sections d'un profil stockées hors de l'agrégat, ou fournies par d'autres modules. */
@Component
class ProfileSections {

	private final PortfolioItemRepository portfolio;

	private final EducationRepository education;

	private final ExperienceRepository experiences;

	private final CertificationRepository certifications;

	private final Projects projects;

	private final QaActivity qa;

	private final Clock clock;

	ProfileSections(PortfolioItemRepository portfolio, EducationRepository education, ExperienceRepository experiences,
			CertificationRepository certifications, Projects projects, QaActivity qa, Clock clock) {
		this.portfolio = portfolio;
		this.education = education;
		this.experiences = experiences;
		this.certifications = certifications;
		this.projects = projects;
		this.qa = qa;
		this.clock = clock;
	}

	/**
	 * @param viewerId spectateur (null = anonyme) : filtre les projets CODEV qu'il a le droit de voir. Les
	 * badges, eux, se calculent sur toute l'activité du membre sans rien révéler des projets privés.
	 */
	Sections load(Profile profile, UUID viewerId) {
		UUID profileId = profile.getId();
		UUID userId = profile.getUserId();
		List<ProjectContribution> visible = projects.contributionsOf(userId, viewerId);
		List<ProjectContribution> all = userId.equals(viewerId) ? visible : projects.contributionsOf(userId, userId);
		return new Sections(portfolio.findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(profileId),
				education.findByProfileIdOrderByDisplayOrderAsc(profileId),
				experiences.findByProfileIdOrderByDisplayOrderAsc(profileId),
				certifications.findByProfileIdOrderByDisplayOrderAsc(profileId), visible, all, qa.statsOf(userId),
				LocalDate.now(clock));
	}

	record Sections(List<PortfolioItem> portfolio, List<Education> education, List<Experience> experiences,
			List<Certification> certifications, List<ProjectContribution> visibleContributions,
			List<ProjectContribution> allContributions, QaStats qaStats, LocalDate today) {
	}

}
