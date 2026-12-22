package com.novacore.profile.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Étape du parcours de formation (facultatif). Remplacé en bloc par son titulaire, comme les liens. */
@Entity
@Table(name = "profile_education")
public class Education {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID profileId;

	@Column(nullable = false)
	private String school;

	private String degree;

	private String fieldOfStudy;

	private LocalDate startedOn;

	private LocalDate endedOn;

	private String description;

	@Column(nullable = false)
	private int displayOrder;

	protected Education() {
	}

	public Education(UUID profileId, String school, String degree, String fieldOfStudy, LocalDate startedOn,
			LocalDate endedOn, String description, int displayOrder) {
		this.id = UUID.randomUUID();
		this.profileId = profileId;
		this.school = school;
		this.degree = degree;
		this.fieldOfStudy = fieldOfStudy;
		this.startedOn = startedOn;
		this.endedOn = endedOn;
		this.description = description;
		this.displayOrder = displayOrder;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProfileId() {
		return profileId;
	}

	public String getSchool() {
		return school;
	}

	public String getDegree() {
		return degree;
	}

	public String getFieldOfStudy() {
		return fieldOfStudy;
	}

	public LocalDate getStartedOn() {
		return startedOn;
	}

	public LocalDate getEndedOn() {
		return endedOn;
	}

	public String getDescription() {
		return description;
	}

	public int getDisplayOrder() {
		return displayOrder;
	}

}
