package com.novacore.profile.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * Réalisation présentée dans le portfolio d'un profil. Agrégat distinct du {@link Profile}
 * (chargé à part) pour ne pas alourdir chaque mise à jour du profil.
 */
@Entity
@Table(name = "profile_portfolio_items")
public class PortfolioItem {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID profileId;

	@Column(nullable = false)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PortfolioKind kind;

	private String description;

	private String role;

	private String repoUrl;

	private String demoUrl;

	private LocalDate startedOn;

	private LocalDate endedOn;

	/** Projet CODEV rattaché, dont le titulaire du profil était membre au moment du rattachement. */
	private UUID codevProjectId;

	@Column(nullable = false)
	private int displayOrder;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "profile_portfolio_technologies", joinColumns = @JoinColumn(name = "item_id"))
	@Column(name = "technology_id", nullable = false)
	private Set<UUID> technologyIds = new LinkedHashSet<>();

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private long version;

	protected PortfolioItem() {
	}

	public static PortfolioItem create(UUID profileId, int displayOrder) {
		PortfolioItem item = new PortfolioItem();
		item.id = UUID.randomUUID();
		item.profileId = profileId;
		item.displayOrder = displayOrder;
		return item;
	}

	/** Les valeurs sont validées en amont (service) ; l'entité garantit seulement la cohérence des dates. */
	public void update(String title, PortfolioKind kind, String description, String role, String repoUrl,
			String demoUrl, LocalDate startedOn, LocalDate endedOn, UUID codevProjectId) {
		if (startedOn != null && endedOn != null && endedOn.isBefore(startedOn)) {
			throw new IllegalArgumentException("La date de fin précède la date de début.");
		}
		this.title = title;
		this.kind = kind;
		this.description = description;
		this.role = role;
		this.repoUrl = repoUrl;
		this.demoUrl = demoUrl;
		this.startedOn = startedOn;
		this.endedOn = endedOn;
		this.codevProjectId = codevProjectId;
	}

	public void replaceTechnologies(Collection<UUID> ids) {
		technologyIds.clear();
		technologyIds.addAll(ids);
	}

	public void moveTo(int displayOrder) {
		this.displayOrder = displayOrder;
	}

	public boolean isOngoing() {
		return startedOn != null && endedOn == null;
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

	public PortfolioKind getKind() {
		return kind;
	}

	public String getDescription() {
		return description;
	}

	public String getRole() {
		return role;
	}

	public String getRepoUrl() {
		return repoUrl;
	}

	public String getDemoUrl() {
		return demoUrl;
	}

	public LocalDate getStartedOn() {
		return startedOn;
	}

	public LocalDate getEndedOn() {
		return endedOn;
	}

	public UUID getCodevProjectId() {
		return codevProjectId;
	}

	public int getDisplayOrder() {
		return displayOrder;
	}

	public Set<UUID> getTechnologyIds() {
		return technologyIds;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
