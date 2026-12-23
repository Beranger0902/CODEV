package com.novacore.community.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.novacore.community.application.CommunityViews.PersonRef;
import com.novacore.community.domain.Community;
import com.novacore.community.domain.CommunityMember;
import com.novacore.community.domain.CommunityMemberRepository;
import com.novacore.community.domain.CommunityRepository;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Component;

/** Chargement d'une communauté et règles d'accès partagées par les services du module. */
@Component
class CommunityAccess {

	private final CommunityRepository communities;

	private final CommunityMemberRepository members;

	private final Accounts accounts;

	CommunityAccess(CommunityRepository communities, CommunityMemberRepository members, Accounts accounts) {
		this.communities = communities;
		this.members = members;
		this.accounts = accounts;
	}

	/** Une communauté masquée par la modération n'est visible que de ses responsables. */
	Community bySlug(String slug, UUID viewerId) {
		Community community = communities.findBySlug(slug == null ? "" : slug.strip().toLowerCase())
			.orElseThrow(CommunityAccess::notFound);
		if (community.isHiddenByModeration() && !membership(community, viewerId).map(CommunityMember::canManage).orElse(false)) {
			throw notFound();
		}
		return community;
	}

	Optional<CommunityMember> membership(Community community, UUID userId) {
		return userId == null ? Optional.empty() : members.findByCommunityIdAndUserId(community.getId(), userId);
	}

	/** Publications et membres : communauté publique, ou membre actif d'une communauté privée. */
	boolean canRead(Community community, Optional<CommunityMember> membership) {
		boolean active = membership.map(CommunityMember::isActive).orElse(false);
		return active || !community.isPrivate();
	}

	void requireRead(Community community, UUID viewerId) {
		if (!canRead(community, membership(community, viewerId))) {
			throw ApiException.forbidden("PRIVATE_COMMUNITY", "Contenu réservé aux membres de cette communauté.");
		}
	}

	CommunityMember requireActive(Community community, UUID userId) {
		return membership(community, userId).filter(CommunityMember::isActive)
			.orElseThrow(() -> ApiException.forbidden("NOT_A_MEMBER", "Rejoignez la communauté pour participer."));
	}

	CommunityMember requireManager(Community community, UUID userId) {
		return membership(community, userId).filter(CommunityMember::canManage)
			.orElseThrow(() -> ApiException.forbidden("NOT_COMMUNITY_MANAGER",
					"Réservé aux responsables et modérateurs de la communauté."));
	}

	CommunityMember requireOwner(Community community, UUID userId) {
		if (!community.getOwnerId().equals(userId)) {
			throw ApiException.forbidden("NOT_COMMUNITY_OWNER", "Réservé au responsable de la communauté.");
		}
		return requireActive(community, userId);
	}

	AccountSummary activeAccount(String username) {
		return accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
	}

	People people() {
		return new People();
	}

	static ApiException notFound() {
		return ApiException.notFound("COMMUNITY_NOT_FOUND", "Communauté introuvable.");
	}

	/** Comptes affichés, avec un cache le temps d'une requête. */
	final class People {

		private final Map<UUID, Optional<AccountSummary>> cache = new HashMap<>();

		Optional<AccountSummary> account(UUID id) {
			return cache.computeIfAbsent(id, accounts::findById);
		}

		PersonRef get(UUID id) {
			return account(id).map(a -> new PersonRef(a.id(), a.username(), a.displayName()))
				.orElse(new PersonRef(id, null, "Compte supprimé"));
		}

	}

}
