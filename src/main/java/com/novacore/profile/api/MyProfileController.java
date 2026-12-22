package com.novacore.profile.api;

import java.io.IOException;
import java.util.List;

import com.novacore.profile.api.ProfileDtos.AvatarResponse;
import com.novacore.profile.api.ProfileDtos.CertificationListRequest;
import com.novacore.profile.api.ProfileDtos.CoreRequest;
import com.novacore.profile.api.ProfileDtos.DomainsRequest;
import com.novacore.profile.api.ProfileDtos.EducationListRequest;
import com.novacore.profile.api.ProfileDtos.ExperienceListRequest;
import com.novacore.profile.api.ProfileDtos.LinksRequest;
import com.novacore.profile.api.ProfileDtos.SkillsRequest;
import com.novacore.profile.api.ProfileDtos.VisibilityRequest;
import com.novacore.profile.application.AvatarService;
import com.novacore.profile.application.CareerService;
import com.novacore.profile.application.ProfileInputs;
import com.novacore.profile.application.ProfileInputs.CertificationInput;
import com.novacore.profile.application.ProfileInputs.EducationInput;
import com.novacore.profile.application.ProfileInputs.ExperienceInput;
import com.novacore.profile.application.ProfileInputs.LinkInput;
import com.novacore.profile.application.ProfileInputs.SkillInput;
import com.novacore.profile.application.ProfileService;
import com.novacore.profile.application.ProfileViews.CertificationView;
import com.novacore.profile.application.ProfileViews.EducationView;
import com.novacore.profile.application.ProfileViews.ExperienceView;
import com.novacore.profile.application.ProfileViews.ProfileDetail;
import com.novacore.profile.application.ProfileViews.ProfilePreview;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Gestion de son propre profil (utilisateur connecté). */
@RestController
@RequestMapping("/api/v1/me/profile")
@Tag(name = "Mon profil")
class MyProfileController {

	private final ProfileService profiles;

	private final CareerService career;

	private final AvatarService avatars;

	MyProfileController(ProfileService profiles, CareerService career, AvatarService avatars) {
		this.profiles = profiles;
		this.career = career;
		this.avatars = avatars;
	}

	@Operation(summary = "Consulter son profil")
	@GetMapping
	ProfileDetail myProfile(@AuthenticationPrincipal Jwt jwt) {
		return profiles.getOwn(CurrentUser.id(jwt));
	}

	@Operation(summary = "Mettre à jour les informations principales")
	@PutMapping
	ProfileDetail updateCore(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CoreRequest r) {
		return profiles.updateCore(CurrentUser.id(jwt),
				new ProfileInputs.CoreUpdate(r.headline(), r.bio(), r.countryCode(), r.city(), r.timezone(),
						r.experienceLevel(), r.availability(), r.openToMentoring(), r.learningGoals(),
						r.collaborationPreferences()));
	}

	@Operation(summary = "Mettre à jour la visibilité du profil")
	@PutMapping("/visibility")
	ProfileDetail updateVisibility(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VisibilityRequest r) {
		return profiles.updateVisibility(CurrentUser.id(jwt),
				new ProfileInputs.VisibilityUpdate(r.visibility(), r.locationVisible()));
	}

	@Operation(summary = "Remplacer la liste des compétences")
	@PutMapping("/skills")
	ProfileDetail updateSkills(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SkillsRequest r) {
		List<SkillInput> skills = r.skills() == null ? List.of()
				: r.skills().stream().map(s -> new SkillInput(s.technologyId(), s.level())).toList();
		return profiles.replaceSkills(CurrentUser.id(jwt), new ProfileInputs.SkillsUpdate(skills));
	}

	@Operation(summary = "Remplacer la liste des domaines")
	@PutMapping("/domains")
	ProfileDetail updateDomains(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DomainsRequest r) {
		return profiles.replaceDomains(CurrentUser.id(jwt), new ProfileInputs.DomainsUpdate(r.domainIds()));
	}

	@Operation(summary = "Remplacer la liste des liens externes")
	@PutMapping("/links")
	ProfileDetail updateLinks(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LinksRequest r) {
		List<LinkInput> links = r.links() == null ? List.of()
				: r.links().stream().map(l -> new LinkInput(l.type(), l.url(), l.displayOrder())).toList();
		return profiles.replaceLinks(CurrentUser.id(jwt), new ProfileInputs.LinksUpdate(links));
	}


	@Operation(summary = "Remplacer le parcours de formation")
	@PutMapping("/education")
	List<EducationView> updateEducation(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody EducationListRequest r) {
		List<EducationInput> items = r.education() == null ? List.of()
				: r.education().stream().map(e -> new EducationInput(e.school(), e.degree(), e.fieldOfStudy(),
						e.startedOn(), e.endedOn(), e.description())).toList();
		return career.replaceEducation(CurrentUser.id(jwt), items);
	}

	@Operation(summary = "Remplacer les expériences professionnelles")
	@PutMapping("/experiences")
	List<ExperienceView> updateExperiences(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ExperienceListRequest r) {
		List<ExperienceInput> items = r.experiences() == null ? List.of()
				: r.experiences().stream().map(e -> new ExperienceInput(e.title(), e.organization(), e.location(),
						e.employmentType(), e.startedOn(), e.endedOn(), e.description())).toList();
		return career.replaceExperiences(CurrentUser.id(jwt), items);
	}

	@Operation(summary = "Remplacer les certifications (déclarées, non vérifiées par la plateforme)")
	@PutMapping("/certifications")
	List<CertificationView> updateCertifications(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CertificationListRequest r) {
		List<CertificationInput> items = r.certifications() == null ? List.of()
				: r.certifications().stream().map(c -> new CertificationInput(c.name(), c.issuer(), c.issuedOn(),
						c.expiresOn(), c.credentialId(), c.credentialUrl())).toList();
		return career.replaceCertifications(CurrentUser.id(jwt), items);
	}

	@Operation(summary = "Téléverser sa photo (JPEG ou PNG, 2 Mo maximum ; réencodée, métadonnées retirées)")
	@PutMapping(path = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	AvatarResponse uploadAvatar(@AuthenticationPrincipal Jwt jwt, @RequestParam("file") MultipartFile file)
			throws IOException {
		return new AvatarResponse(avatars.upload(CurrentUser.id(jwt), file.getBytes()));
	}

	@Operation(summary = "Retirer sa photo")
	@DeleteMapping("/avatar")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeAvatar(@AuthenticationPrincipal Jwt jwt) {
		avatars.remove(CurrentUser.id(jwt));
	}

	@Operation(summary = "Prévisualiser son profil tel qu'un visiteur le voit (viewer = ANONYMOUS ou MEMBER)")
	@GetMapping("/preview")
	ProfilePreview preview(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "ANONYMOUS") String viewer) {
		return profiles.preview(CurrentUser.id(jwt), viewer);
	}

	@Operation(summary = "Exporter son profil complet (fichier JSON)")
	@GetMapping("/export")
	ResponseEntity<ProfileDetail> export(@AuthenticationPrincipal Jwt jwt) {
		ProfileDetail profile = profiles.getOwn(CurrentUser.id(jwt));
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("profil-" + profile.username() + ".json").build().toString())
			.body(profile);
	}

}
