package com.novacore.profile.domain;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Certification officielle déclarée par le membre. La plateforme ne la vérifie pas : elle est affichée
 * comme déclarée, à côté de l'identifiant et du lien fournis par l'organisme pour la contrôler.
 */
@Entity
@Table(name = "profile_certifications")
public class Certification {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID profileId;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String issuer;

	private LocalDate issuedOn;

	private LocalDate expiresOn;

	private String credentialId;

	private String credentialUrl;

	@Column(nullable = false)
	private int displayOrder;

	protected Certification() {
	}

	public Certification(UUID profileId, String name, String issuer, LocalDate issuedOn, LocalDate expiresOn,
			String credentialId, String credentialUrl, int displayOrder) {
		this.id = UUID.randomUUID();
		this.profileId = profileId;
		this.name = name;
		this.issuer = issuer;
		this.issuedOn = issuedOn;
		this.expiresOn = expiresOn;
		this.credentialId = credentialId;
		this.credentialUrl = credentialUrl;
		this.displayOrder = displayOrder;
	}

	public boolean isExpired(LocalDate today) {
		return expiresOn != null && expiresOn.isBefore(today);
	}

	public UUID getId() {
		return id;
	}

	public UUID getProfileId() {
		return profileId;
	}

	public String getName() {
		return name;
	}

	public String getIssuer() {
		return issuer;
	}

	public LocalDate getIssuedOn() {
		return issuedOn;
	}

	public LocalDate getExpiresOn() {
		return expiresOn;
	}

	public String getCredentialId() {
		return credentialId;
	}

	public String getCredentialUrl() {
		return credentialUrl;
	}

	public int getDisplayOrder() {
		return displayOrder;
	}

}
