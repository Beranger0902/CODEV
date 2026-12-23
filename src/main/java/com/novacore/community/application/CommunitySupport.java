package com.novacore.community.application;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.community.domain.Community;
import com.novacore.community.domain.CommunityCommentRepository;
import com.novacore.community.domain.CommunityInvitationRepository;
import com.novacore.community.domain.CommunityMember;
import com.novacore.community.domain.CommunityMemberRepository;
import com.novacore.community.domain.CommunityPost;
import com.novacore.community.domain.CommunityPostRepository;
import com.novacore.community.domain.CommunityRepository;
import com.novacore.community.domain.MemberRole;
import com.novacore.community.domain.MemberStatus;
import com.novacore.identity.AccountDeleted;
import com.novacore.moderation.ModerationDesk;
import com.novacore.moderation.ModerationDesk.DeskCase;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Traitement des signalements d'une communauté par ses responsables (modération déléguée) et nettoyage
 * à la suppression d'un compte.
 */
@Service
@Transactional
public class CommunitySupport {

	private final CommunityRepository communities;

	private final CommunityMemberRepository members;

	private final CommunityInvitationRepository invitations;

	private final CommunityPostRepository posts;

	private final CommunityCommentRepository comments;

	private final CommunityAccess access;

	private final ModerationDesk desk;

	CommunitySupport(CommunityRepository communities, CommunityMemberRepository members,
			CommunityInvitationRepository invitations, CommunityPostRepository posts, CommunityCommentRepository comments,
			CommunityAccess access, ModerationDesk desk) {
		this.communities = communities;
		this.members = members;
		this.invitations = invitations;
		this.posts = posts;
		this.comments = comments;
		this.access = access;
		this.desk = desk;
	}

	// --- traitement des signalements par les responsables ---

	@Transactional(readOnly = true)
	public Page<DeskCase> reports(String slug, UUID actorId, Pageable pageable) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		return desk.openCases(c.getId(), pageable);
	}

	public void resolveReport(String slug, UUID actorId, UUID caseId, boolean removeContent, String note,
			ClientInfo client) {
		desk.resolve(caseInScope(slug, actorId, caseId).id(), actorId, removeContent, note, client);
	}

	public void dismissReport(String slug, UUID actorId, UUID caseId, String note, ClientInfo client) {
		desk.dismiss(caseInScope(slug, actorId, caseId).id(), actorId, note, client);
	}

	/** Un responsable ne traite que les dossiers de sa communauté. */
	private DeskCase caseInScope(String slug, UUID actorId, UUID caseId) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		return desk.openCase(caseId)
			.filter(x -> c.getId().equals(x.scopeId()))
			.orElseThrow(() -> ApiException.notFound("CASE_NOT_FOUND", "Dossier introuvable."));
	}

	// --- suppression d'un compte ---

	/**
	 * Ses publications et commentaires sont effacés ; il quitte ses communautés. S'il en était responsable,
	 * la responsabilité passe au modérateur le plus ancien, sinon au membre le plus ancien ; une communauté
	 * restée sans membre est supprimée.
	 */
	@ApplicationModuleListener
	void on(AccountDeleted event) {
		UUID userId = event.userId();
		Set<UUID> touched = new HashSet<>(comments.postsCommentedBy(userId));
		List<CommunityPost> own = posts.findByAuthorId(userId);
		comments.deleteAllOf(userId);
		posts.deleteAll(own);
		own.forEach(p -> touched.remove(p.getId()));
		posts.flush();
		if (!touched.isEmpty()) {
			posts.recount(touched);
		}
		invitations.deleteAllOf(userId);
		for (CommunityMember membership : members.findByUserId(userId)) {
			Community c = communities.findById(membership.getCommunityId()).orElse(null);
			if (c == null) {
				continue;
			}
			if (membership.getRole() == MemberRole.OWNER) {
				Optional<CommunityMember> next = members.findByCommunityIdAndStatus(c.getId(), MemberStatus.ACTIVE)
					.stream()
					.filter(m -> !m.getUserId().equals(userId))
					.min(Comparator.comparing((CommunityMember m) -> m.getRole() == MemberRole.MODERATOR ? 0 : 1)
						.thenComparing(CommunityMember::getJoinedAt));
				if (next.isEmpty()) {
					communities.delete(c);
					continue;
				}
				next.get().changeRole(MemberRole.OWNER);
				c.transferTo(next.get().getUserId());
			}
			if (membership.isActive()) {
				communities.addMembers(c.getId(), -1);
			}
			members.delete(membership);
		}
	}

}
