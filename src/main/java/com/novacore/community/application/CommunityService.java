package com.novacore.community.application;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.novacore.catalog.Catalog;
import com.novacore.community.application.CommunityViews.CommunityDetail;
import com.novacore.community.application.CommunityViews.CommunityRef;
import com.novacore.community.application.CommunityViews.CommunitySummary;
import com.novacore.community.application.CommunityViews.Membership;
import com.novacore.community.application.CommunityViews.MemberView;
import com.novacore.community.domain.Community;
import com.novacore.community.domain.CommunityKind;
import com.novacore.community.domain.CommunityMember;
import com.novacore.community.domain.CommunityMemberRepository;
import com.novacore.community.domain.CommunityRepository;
import com.novacore.community.domain.CommunityVisibility;
import com.novacore.community.domain.JoinPolicy;
import com.novacore.community.domain.MemberRole;
import com.novacore.community.domain.MemberStatus;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Communautés : création, page, mise à jour, suppression, répertoire et chapitres. */
@Service
@Transactional
public class CommunityService {

	private final CommunityRepository communities;

	private final CommunityMemberRepository members;

	private final CommunityAccess access;

	private final Catalog catalog;

	private final AuditLogger audit;

	private final Clock clock;

	CommunityService(CommunityRepository communities, CommunityMemberRepository members, CommunityAccess access,
			Catalog catalog, AuditLogger audit, Clock clock) {
		this.communities = communities;
		this.members = members;
		this.access = access;
		this.catalog = catalog;
		this.audit = audit;
		this.clock = clock;
	}

	/** Le créateur devient responsable (OWNER) et premier membre. */
	public CommunityDetail create(UUID ownerId, CommunityInput input, ClientInfo client) {
		if (communities.countByOwnerId(ownerId) >= CommunityRules.MAX_OWNED) {
			throw ApiException.conflict("TOO_MANY_COMMUNITIES",
					"Vous gérez déjà " + CommunityRules.MAX_OWNED + " communautés.");
		}
		String name = CommunityRules.requireText(input.name(), 3, 100, "INVALID_NAME", "Le nom");
		Community community = Community.create(uniqueSlug(name), ownerId);
		apply(community, input, name);
		Community saved = communities.saveAndFlush(community);
		members.save(new CommunityMember(saved.getId(), ownerId, MemberRole.OWNER, MemberStatus.ACTIVE, clock.instant()));
		communities.addMembers(saved.getId(), 1);
		audit.record(ownerId, "COMMUNITY_CREATED", "COMMUNITY", saved.getId(), client);
		return detail(saved.getSlug(), ownerId);
	}

	@Transactional(readOnly = true)
	public CommunityDetail detail(String slug, UUID viewerId) {
		Community c = access.bySlug(slug, viewerId);
		Optional<CommunityMember> membership = access.membership(c, viewerId);
		CommunityAccess.People people = access.people();
		List<MemberView> managers = members
			.findByCommunityIdAndStatusAndRoleIn(c.getId(), MemberStatus.ACTIVE,
					EnumSet.of(MemberRole.OWNER, MemberRole.MODERATOR))
			.stream()
			.map(m -> memberView(m, people))
			.toList();
		CommunityRef parent = c.getParentId() == null ? null
				: communities.findById(c.getParentId()).filter(p -> !p.isHiddenByModeration()).map(CommunityService::ref)
					.orElse(null);
		List<CommunityRef> chapters = communities.findByParentIdAndHiddenByModerationFalseOrderByNameAsc(c.getId())
			.stream()
			.map(CommunityService::ref)
			.toList();
		boolean active = membership.map(CommunityMember::isActive).orElse(false);
		boolean manager = membership.map(CommunityMember::canManage).orElse(false);
		return new CommunityDetail(c.getId(), c.getSlug(), c.getName(), c.getDescription(), c.getRules(),
				c.getKind().name(), c.getCountryCode(), c.getCity(), c.getInstitution(), c.getJoinPolicy().name(),
				c.getVisibility().name(), communities.memberCountOf(c.getId()), catalog.technologies(c.getTechnologyIds()),
				catalog.domains(c.getDomainIds()), parent, chapters, managers, membership.map(CommunityService::membership)
					.orElse(null),
				access.canRead(c, membership), active, manager, c.getOwnerId().equals(viewerId),
				CommunityViews.REPORTING_PROCEDURE, c.getCreatedAt());
	}

	/** Mise à jour par les responsables ; seul le responsable principal peut changer la politique d'adhésion. */
	public CommunityDetail update(String slug, UUID actorId, CommunityInput input, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		CommunityMember actor = access.requireManager(c, actorId);
		String name = CommunityRules.requireText(input.name(), 3, 100, "INVALID_NAME", "Le nom");
		JoinPolicy policy = CommunityRules.parse(JoinPolicy.class, input.joinPolicy(), c.getJoinPolicy(), "INVALID_POLICY");
		CommunityVisibility visibility = CommunityRules.parse(CommunityVisibility.class, input.visibility(),
				c.getVisibility(), "INVALID_VISIBILITY");
		if (actor.getRole() != MemberRole.OWNER && (policy != c.getJoinPolicy() || visibility != c.getVisibility())) {
			throw ApiException.forbidden("NOT_COMMUNITY_OWNER",
					"Seul le responsable peut changer la politique d'adhésion et la visibilité.");
		}
		apply(c, input, name);
		audit.record(actorId, "COMMUNITY_UPDATED", "COMMUNITY", c.getId(), client);
		return detail(c.getSlug(), actorId);
	}

	public void delete(String slug, UUID actorId, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		access.requireOwner(c, actorId);
		communities.delete(c);
		audit.record(actorId, "COMMUNITY_DELETED", "COMMUNITY", c.getId(), client);
	}

	/** Répertoire par technologie, domaine (métier), pays, type ou texte. */
	@Transactional(readOnly = true)
	public Page<CommunitySummary> directory(String kind, UUID technologyId, UUID domainId, String country,
			UUID parentId, String search, UUID viewerId, Pageable pageable) {
		CommunityKind parsedKind = StringUtils.hasText(kind)
				? CommunityRules.parse(CommunityKind.class, kind, null, "INVALID_KIND") : null;
		String countryCode = CommunityRules.country(country);
		String term = StringUtils.hasText(search) ? search.strip() : "";
		return communities
			.directory(parsedKind, technologyId, domainId, countryCode == null ? "" : countryCode, parentId, term,
					pageable)
			.map(c -> summary(c, viewerId));
	}

	/** Communautés dont le membre fait partie (actif) ou qu'il a demandé à rejoindre. */
	@Transactional(readOnly = true)
	public List<CommunitySummary> mine(UUID userId) {
		return members.findByUserId(userId)
			.stream()
			.filter(m -> m.getStatus() != MemberStatus.BANNED)
			.map(m -> communities.findById(m.getCommunityId()))
			.flatMap(Optional::stream)
			.map(c -> summary(c, userId))
			.toList();
	}

	CommunitySummary summary(Community c, UUID viewerId) {
		String description = c.getDescription() == null || c.getDescription().length() <= 200 ? c.getDescription()
				: c.getDescription().substring(0, 199) + "…";
		CommunityRef parent = c.getParentId() == null ? null
				: communities.findById(c.getParentId()).map(CommunityService::ref).orElse(null);
		return new CommunitySummary(c.getId(), c.getSlug(), c.getName(), description, c.getKind().name(),
				c.getCountryCode(), c.getCity(), c.getInstitution(), c.getJoinPolicy().name(), c.getVisibility().name(),
				c.getMemberCount(), catalog.technologies(c.getTechnologyIds()), catalog.domains(c.getDomainIds()), parent,
				access.membership(c, viewerId).map(CommunityService::membership).orElse(null));
	}

	static MemberView memberView(CommunityMember m, CommunityAccess.People people) {
		var person = people.get(m.getUserId());
		return new MemberView(m.getUserId(), person.username(), person.displayName(), m.getRole().name(),
				m.getStatus().name(), m.getJoinedAt());
	}

	static CommunityRef ref(Community c) {
		return new CommunityRef(c.getId(), c.getSlug(), c.getName());
	}

	private static Membership membership(CommunityMember m) {
		return new Membership(m.getRole().name(), m.getStatus().name());
	}

	/**
	 * Chapitre local : pays obligatoire ; établissement : nom obligatoire ; communauté parente existante, non
	 * masquée et différente de soi-même.
	 */
	private void apply(Community c, CommunityInput input, String name) {
		CommunityKind kind = CommunityRules.parse(CommunityKind.class, input.kind(), CommunityKind.TOPIC, "INVALID_KIND");
		String country = CommunityRules.country(input.countryCode());
		String institution = CommunityRules.optionalText(input.institution(), 150, "INVALID_INSTITUTION",
				"L'établissement");
		if (kind == CommunityKind.LOCAL_CHAPTER && country == null) {
			throw ApiException.badRequest("COUNTRY_REQUIRED", "Un chapitre local indique son pays.");
		}
		if (kind == CommunityKind.INSTITUTION && institution == null) {
			throw ApiException.badRequest("INSTITUTION_REQUIRED", "Indiquez l'établissement de la communauté.");
		}
		UUID parentId = input.parentId();
		if (parentId != null && (parentId.equals(c.getId())
				|| communities.findById(parentId).filter(p -> !p.isHiddenByModeration()).isEmpty())) {
			throw ApiException.badRequest("INVALID_PARENT", "Communauté parente introuvable.");
		}
		List<UUID> techs = CommunityRules.distinct(input.technologyIds(), CommunityRules.MAX_TECHNOLOGIES,
				"TOO_MANY_TECHNOLOGIES", "Pas plus de " + CommunityRules.MAX_TECHNOLOGIES + " technologies.");
		if (!techs.isEmpty() && catalog.existingTechnologyIds(techs).size() != techs.size()) {
			throw ApiException.badRequest("UNKNOWN_TECHNOLOGY", "Une ou plusieurs technologies sont inconnues.");
		}
		List<UUID> domains = CommunityRules.distinct(input.domainIds(), CommunityRules.MAX_DOMAINS, "TOO_MANY_DOMAINS",
				"Pas plus de " + CommunityRules.MAX_DOMAINS + " domaines.");
		if (!domains.isEmpty() && catalog.existingDomainIds(domains).size() != domains.size()) {
			throw ApiException.badRequest("UNKNOWN_DOMAIN", "Un ou plusieurs domaines sont inconnus.");
		}
		c.update(name, CommunityRules.optionalText(input.description(), 2000, "INVALID_DESCRIPTION", "La description"),
				CommunityRules.optionalText(input.rules(), 5000, "INVALID_RULES", "Le règlement"), kind, parentId, country,
				CommunityRules.optionalText(input.city(), 80, "INVALID_CITY", "La ville"), institution,
				CommunityRules.parse(JoinPolicy.class, input.joinPolicy(), c.getJoinPolicy(), "INVALID_POLICY"),
				CommunityRules.parse(CommunityVisibility.class, input.visibility(), c.getVisibility(),
						"INVALID_VISIBILITY"),
				techs, domains);
	}

	private String uniqueSlug(String name) {
		String base = CommunityRules.slugify(name);
		String slug = base;
		for (int i = 2; communities.existsBySlug(slug); i++) {
			slug = base + "-" + i;
		}
		return slug;
	}

	public record CommunityInput(String name, String description, String rules, String kind, UUID parentId,
			String countryCode, String city, String institution, String joinPolicy, String visibility,
			List<UUID> technologyIds, List<UUID> domainIds) {
	}

}
