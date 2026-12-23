package com.novacore.community.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.catalog.DomainView;
import com.novacore.catalog.TechnologyView;

public final class CommunityViews {

	/** Procédure affichée sur chaque page de communauté (complément §24 : signalement et contestation). */
	static final String REPORTING_PROCEDURE = "Pour signaler un contenu ou un membre, utilisez le bouton « Signaler » : "
			+ "les responsables de la communauté et l'équipe de modération de CODEV examinent chaque signalement. "
			+ "Pour contester une décision, répondez à l'e-mail reçu ou écrivez aux responsables : la contestation "
			+ "est réexaminée par une autre personne que celle qui a décidé.";

	private CommunityViews() {
	}

	public record PersonRef(UUID id, String username, String displayName) {
	}

	public record CommunityRef(UUID id, String slug, String name) {
	}

	public record Membership(String role, String status) {
	}

	public record CommunitySummary(UUID id, String slug, String name, String description, String kind,
			String countryCode, String city, String institution, String joinPolicy, String visibility,
			int memberCount, List<TechnologyView> technologies, List<DomainView> domains, CommunityRef parent,
			Membership viewerMembership) {
	}

	/**
	 * @param canRead le lecteur peut voir publications et membres (communauté publique, ou membre actif)
	 * @param canPost le lecteur peut publier (membre actif)
	 */
	public record CommunityDetail(UUID id, String slug, String name, String description, String rules, String kind,
			String countryCode, String city, String institution, String joinPolicy, String visibility,
			int memberCount, List<TechnologyView> technologies, List<DomainView> domains, CommunityRef parent,
			List<CommunityRef> chapters, List<MemberView> managers, Membership viewerMembership, boolean canRead,
			boolean canPost, boolean canManage, boolean isOwner, String reportingProcedure, Instant createdAt) {
	}

	public record MemberView(UUID userId, String username, String displayName, String role, String status,
			Instant joinedAt) {
	}

	public record InvitationView(UUID id, CommunityRef community, PersonRef inviter, PersonRef invitee,
			String status, Instant createdAt) {
	}

	public record PostView(UUID id, UUID communityId, String kind, String title, String body, String linkUrl,
			PersonRef author, boolean pinned, int commentCount, Instant createdAt, Instant editedAt, boolean canEdit,
			boolean canDelete, boolean canPin) {
	}

	public record CommentView(UUID id, UUID postId, PersonRef author, String body, Instant createdAt,
			Instant editedAt, boolean canEdit, boolean canDelete) {
	}

	/** @param type JOINED, POSTED ou COMMENTED */
	public record ActivityItem(String type, Instant at, PersonRef actor, UUID postId, String postTitle) {
	}

}
