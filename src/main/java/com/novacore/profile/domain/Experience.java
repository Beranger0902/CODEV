package com.novacore.profile.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Expérience professionnelle (facultative). Fin absente = poste actuel. */
@Entity
@Table(name = "profile_experiences")
public class Experience {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID profileId;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private String organization;

	private String location;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private EmploymentType employmentType;

	@Column(nullable = false)
	private LocalDate startedOn;

	private LocalDate endedOn;

	private String description;

	@Column(nullable = false)
	private int displayOrder;

	protected Experience() {
	}

	public Experience(UUID profileId, String title, String organization, String location,
			EmploymentType employmentType, LocalDate startedOn, LocalDate endedOn, String description,
			int displayOrder) {
		this.id = UUID.randomUUID();
		this.profileId = profileId;
		this.title = title;
		this.organization = organization;
		this.location = location;
		this.employmentType = employmentType;
		this.startedOn = startedOn;
		this.endedOn = endedOn;
		this.description = description;
		this.displayOrder = displayOrder;
	}

	public boolean isCurrent() {
		return endedOn == null;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProfileId() {
		return profileId;
	}

	public String getTitle() {
		return title;
	}

	public String getOrganization() {
		return organization;
	}

	public String getLocation() {
		return location;
	}

	public EmploymentType getEmploymentType() {
		return employmentType;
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
