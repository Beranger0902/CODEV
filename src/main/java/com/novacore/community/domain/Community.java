package com.novacore.community.domain;

import java.time.Instant;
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

/** Communauté : page publique, règles et politique d'adhésion. Les membres sont un agrégat à part. */
@Entity
@Table(name = "communities")
public class Community {

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private String slug;

	@Column(nullable = false)
	private String name;

	private String description;

	private String rules;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CommunityKind kind;

	private UUID parentId;

	private String countryCode;

	private String city;

	private String institution;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private JoinPolicy joinPolicy = JoinPolicy.OPEN;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CommunityVisibility visibility = CommunityVisibility.PUBLIC;

	@Column(nullable = false)
	private UUID ownerId;

	/** Tenu par UPDATE atomique (adhésions simultanées). */
	@Column(nullable = false, insertable = false, updatable = false)
	private int memberCount;

	@Column(nullable = false)
	private boolean hiddenByModeration;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "community_technologies", joinColumns = @JoinColumn(name = "community_id"))
	@Column(name = "technology_id", nullable = false)
	private Set<UUID> technologyIds = new LinkedHashSet<>();

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "community_domains", joinColumns = @JoinColumn(name = "community_id"))
	@Column(name = "domain_id", nullable = false)
	private Set<UUID> domainIds = new LinkedHashSet<>();

	@CreationTimestamp
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(nullable = false)
	private Instant updatedAt;

	@Version
	private long version;

	protected Community() {
	}

	public static Community create(String slug, UUID ownerId) {
		Community c = new Community();
		c.id = UUID.randomUUID();
		c.slug = slug;
		c.ownerId = ownerId;
		return c;
	}

	/** Les valeurs sont validées en amont (service). */
	public void update(String name, String description, String rules, CommunityKind kind, UUID parentId,
			String countryCode, String city, String institution, JoinPolicy joinPolicy,
			CommunityVisibility visibility, Collection<UUID> technologyIds, Collection<UUID> domainIds) {
		this.name = name;
		this.description = description;
		this.rules = rules;
		this.kind = kind;
		this.parentId = parentId;
		this.countryCode = countryCode;
		this.city = city;
		this.institution = institution;
		this.joinPolicy = joinPolicy;
		this.visibility = visibility;
		this.technologyIds.clear();
		this.technologyIds.addAll(technologyIds);
		this.domainIds.clear();
		this.domainIds.addAll(domainIds);
	}

	public void transferTo(UUID newOwnerId) {
		this.ownerId = newOwnerId;
	}

	public void hideByModeration() {
		hiddenByModeration = true;
	}

	public void restoreFromModeration() {
		hiddenByModeration = false;
	}

	public boolean isPrivate() {
		return visibility == CommunityVisibility.PRIVATE;
	}

	public UUID getId() {
		return id;
	}

	public String getSlug() {
		return slug;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public String getRules() {
		return rules;
	}

	public CommunityKind getKind() {
		return kind;
	}

	public UUID getParentId() {
		return parentId;
	}

	public String getCountryCode() {
		return countryCode;
	}

	public String getCity() {
		return city;
	}

	public String getInstitution() {
		return institution;
	}

	public JoinPolicy getJoinPolicy() {
		return joinPolicy;
	}

	public CommunityVisibility getVisibility() {
		return visibility;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public int getMemberCount() {
		return memberCount;
	}

	public boolean isHiddenByModeration() {
		return hiddenByModeration;
	}

	public Set<UUID> getTechnologyIds() {
		return technologyIds;
	}

	public Set<UUID> getDomainIds() {
		return domainIds;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
