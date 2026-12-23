package com.novacore.community.application;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.novacore.community.application.CommunityViews.InvitationView;
import com.novacore.community.application.CommunityViews.MemberView;
import com.novacore.community.domain.Community;
import com.novacore.community.domain.CommunityInvitation;
import com.novacore.community.domain.CommunityInvitationRepository;
import com.novacore.community.domain.CommunityMember;
import com.novacore.community.domain.CommunityMemberRepository;
import com.novacore.community.domain.CommunityRepository;
import com.novacore.community.domain.InvitationStatus;
import com.novacore.community.domain.JoinPolicy;
import com.novacore.community.domain.MemberRole;
import com.novacore.community.domain.MemberStatus;
import com.novacore.identity.AccountSummary;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adhésion, départ, membres et rôles, exclusions, transfert de responsabilité et invitations.
 * Les changements de rôle, exclusions et transferts sont audités.
 */
@Service
@Transactional
public class MembershipService {

	private final CommunityRepository communities;

	private final CommunityMemberRepository members;

	private final CommunityInvitationRepository invitations;

	private final CommunityAccess access;

	private final Notifier notifier;

	private final AuditLogger audit;

	private final Clock clock;

	MembershipService(CommunityRepository communities, CommunityMemberRepository members,
			CommunityInvitationRepository invitations, CommunityAccess access, Notifier notifier, AuditLogger audit,
			Clock clock) {
		this.communities = communities;
		this.members = members;
		this.invitations = invitations;
		this.access = access;
		this.notifier = notifier;
		this.audit = audit;
		this.clock = clock;
	}

	/**
	 * Adhésion ouverte : immédiate ; sur validation : demande en attente (les responsables sont prévenus) ;
	 * sur invitation : seulement avec une invitation en attente, qui est alors acceptée.
	 */
	public MemberView join(String slug, UUID userId) {
		Community c = access.bySlug(slug, userId);
		Optional<CommunityMember> existing = access.membership(c, userId);
		if (existing.isPresent()) {
			return switch (existing.get().getStatus()) {
				case ACTIVE, PENDING -> CommunityService.memberView(existing.get(), access.people());
				case BANNED -> throw ApiException.forbidden("BANNED", "Vous avez été exclu de cette communauté.");
			};
		}
		Optional<CommunityInvitation> invitation = invitations.findByCommunityIdAndInviteeIdAndStatus(c.getId(), userId,
				InvitationStatus.PENDING);
		if (invitation.isPresent()) {
			invitation.get().close(InvitationStatus.ACCEPTED, clock.instant());
			return activate(c, members.save(new CommunityMember(c.getId(), userId, MemberRole.MEMBER,
					MemberStatus.ACTIVE, clock.instant())));
		}
		return switch (c.getJoinPolicy()) {
			case OPEN -> activate(c, members.save(new CommunityMember(c.getId(), userId, MemberRole.MEMBER,
					MemberStatus.ACTIVE, clock.instant())));
			case APPROVAL -> {
				CommunityMember pending = members.save(new CommunityMember(c.getId(), userId, MemberRole.MEMBER,
						MemberStatus.PENDING, clock.instant()));
				notifier.notifyAll(managerIds(c), userId, "COMMUNITY_JOIN_REQUEST", "Demande d'adhésion",
						c.getName(), "/communities/" + c.getSlug() + "/members?status=PENDING");
				yield CommunityService.memberView(pending, access.people());
			}
			case INVITE_ONLY -> throw ApiException.forbidden("INVITATION_REQUIRED",
					"Cette communauté se rejoint sur invitation.");
		};
	}

	/** Départ : le responsable doit d'abord transmettre la communauté. */
	public void leave(String slug, UUID userId) {
		Community c = access.bySlug(slug, userId);
		CommunityMember member = access.membership(c, userId)
			.filter(m -> m.getStatus() != MemberStatus.BANNED)
			.orElseThrow(() -> ApiException.notFound("NOT_A_MEMBER", "Vous n'êtes pas membre de cette communauté."));
		if (member.getRole() == MemberRole.OWNER) {
			throw ApiException.conflict("OWNER_CANNOT_LEAVE",
					"Transmettez la responsabilité de la communauté avant de la quitter.");
		}
		boolean wasActive = member.isActive();
		members.delete(member);
		if (wasActive) {
			communities.addMembers(c.getId(), -1);
		}
	}

	/** Membres d'une communauté (publique, ou pour ses membres) ; les responsables voient aussi les demandes et exclus. */
	@Transactional(readOnly = true)
	public Page<MemberView> members(String slug, UUID viewerId, String status, Pageable pageable) {
		Community c = access.bySlug(slug, viewerId);
		access.requireRead(c, viewerId);
		MemberStatus wanted = CommunityRules.parse(MemberStatus.class, status, MemberStatus.ACTIVE, "INVALID_STATUS");
		if (wanted != MemberStatus.ACTIVE) {
			access.requireManager(c, viewerId);
		}
		CommunityAccess.People people = access.people();
		return members.findByCommunityIdAndStatusOrderByJoinedAtAsc(c.getId(), wanted, pageable)
			.map(m -> CommunityService.memberView(m, people));
	}

	public MemberView approve(String slug, UUID actorId, UUID userId, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		CommunityMember member = load(c, userId);
		if (member.getStatus() != MemberStatus.PENDING) {
			throw ApiException.conflict("NOT_PENDING", "Aucune demande d'adhésion en attente pour ce membre.");
		}
		audit.record(actorId, "COMMUNITY_MEMBER_APPROVED", "COMMUNITY", c.getId(), client, "user=" + userId);
		notifier.notify(new Notice(userId, actorId, "COMMUNITY_APPROVED", "Bienvenue dans la communauté", c.getName(),
				"/communities/" + c.getSlug()));
		return activate(c, member);
	}

	public void reject(String slug, UUID actorId, UUID userId, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		CommunityMember member = load(c, userId);
		if (member.getStatus() != MemberStatus.PENDING) {
			throw ApiException.conflict("NOT_PENDING", "Aucune demande d'adhésion en attente pour ce membre.");
		}
		members.delete(member);
		audit.record(actorId, "COMMUNITY_MEMBER_REJECTED", "COMMUNITY", c.getId(), client, "user=" + userId);
	}

	/** Rôles : seul le responsable nomme ou retire les modérateurs. */
	public MemberView changeRole(String slug, UUID actorId, UUID userId, String role, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		access.requireOwner(c, actorId);
		MemberRole target = CommunityRules.parse(MemberRole.class, role, null, "INVALID_ROLE");
		if (target == MemberRole.OWNER) {
			throw ApiException.badRequest("INVALID_ROLE", "Utilisez le transfert de responsabilité.");
		}
		CommunityMember member = load(c, userId);
		if (!member.isActive() || member.getRole() == MemberRole.OWNER) {
			throw ApiException.conflict("INVALID_MEMBER", "Ce membre ne peut pas changer de rôle.");
		}
		member.changeRole(target);
		audit.record(actorId, "COMMUNITY_ROLE_CHANGED", "COMMUNITY", c.getId(), client, userId + " -> " + target);
		return CommunityService.memberView(member, access.people());
	}

	/** Retrait ou exclusion par un responsable ; un modérateur ne peut viser ni le responsable ni un autre modérateur. */
	public void remove(String slug, UUID actorId, UUID userId, boolean ban, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		CommunityMember actor = access.requireManager(c, actorId);
		CommunityMember member = load(c, userId);
		if (member.getRole() == MemberRole.OWNER
				|| (member.getRole() == MemberRole.MODERATOR && actor.getRole() != MemberRole.OWNER)) {
			throw ApiException.forbidden("CANNOT_REMOVE_MANAGER", "Vous ne pouvez pas retirer ce responsable.");
		}
		boolean wasActive = member.isActive();
		if (ban) {
			member.ban();
		}
		else {
			members.delete(member);
		}
		if (wasActive) {
			communities.addMembers(c.getId(), -1);
		}
		audit.record(actorId, ban ? "COMMUNITY_MEMBER_BANNED" : "COMMUNITY_MEMBER_REMOVED", "COMMUNITY", c.getId(),
				client, "user=" + userId);
	}

	public void unban(String slug, UUID actorId, UUID userId, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		CommunityMember member = load(c, userId);
		if (member.getStatus() != MemberStatus.BANNED) {
			throw ApiException.conflict("NOT_BANNED", "Ce membre n'est pas exclu.");
		}
		members.delete(member);
		audit.record(actorId, "COMMUNITY_MEMBER_UNBANNED", "COMMUNITY", c.getId(), client, "user=" + userId);
	}

	/** Le responsable transmet la communauté à un membre actif, et devient modérateur. */
	public void transferOwnership(String slug, UUID actorId, UUID newOwnerId, ClientInfo client) {
		Community c = access.bySlug(slug, actorId);
		CommunityMember owner = access.requireOwner(c, actorId);
		CommunityMember next = load(c, newOwnerId);
		if (!next.isActive() || next.getUserId().equals(actorId)) {
			throw ApiException.conflict("INVALID_MEMBER", "Choisissez un membre actif de la communauté.");
		}
		owner.changeRole(MemberRole.MODERATOR);
		next.changeRole(MemberRole.OWNER);
		c.transferTo(newOwnerId);
		audit.record(actorId, "COMMUNITY_OWNERSHIP_TRANSFERRED", "COMMUNITY", c.getId(), client, "to=" + newOwnerId);
	}

	// --- invitations ---

	/** Les responsables invitent ; dans une communauté ouverte, tout membre actif peut inviter. */
	public InvitationView invite(String slug, UUID actorId, String username) {
		Community c = access.bySlug(slug, actorId);
		CommunityMember actor = access.requireActive(c, actorId);
		if (!actor.canManage() && c.getJoinPolicy() != JoinPolicy.OPEN) {
			throw ApiException.forbidden("NOT_COMMUNITY_MANAGER", "Seuls les responsables invitent dans cette communauté.");
		}
		AccountSummary invitee = access.activeAccount(username);
		Optional<CommunityMember> existing = access.membership(c, invitee.id());
		if (existing.isPresent()) {
			throw ApiException.conflict(existing.get().getStatus() == MemberStatus.BANNED ? "BANNED" : "ALREADY_MEMBER",
					"Ce membre fait déjà partie de la communauté, ou en a été exclu.");
		}
		CommunityInvitation invitation = invitations
			.findByCommunityIdAndInviteeIdAndStatus(c.getId(), invitee.id(), InvitationStatus.PENDING)
			.orElseGet(() -> {
				CommunityInvitation created = invitations.save(new CommunityInvitation(c.getId(), actorId, invitee.id(),
						clock.instant()));
				notifier.notify(new Notice(invitee.id(), actorId, "COMMUNITY_INVITATION",
						"Invitation à rejoindre une communauté", c.getName(), "/communities/" + c.getSlug()));
				return created;
			});
		return invitationView(invitation, c);
	}

	@Transactional(readOnly = true)
	public List<InvitationView> myInvitations(UUID userId) {
		return invitations.findByInviteeIdAndStatusOrderByCreatedAtDesc(userId, InvitationStatus.PENDING)
			.stream()
			.map(i -> communities.findById(i.getCommunityId()).map(c -> invitationView(i, c)))
			.flatMap(Optional::stream)
			.toList();
	}

	@Transactional(readOnly = true)
	public List<InvitationView> pendingInvitations(String slug, UUID actorId) {
		Community c = access.bySlug(slug, actorId);
		access.requireManager(c, actorId);
		return invitations.findByCommunityIdAndStatusOrderByCreatedAtDesc(c.getId(), InvitationStatus.PENDING)
			.stream()
			.map(i -> invitationView(i, c))
			.toList();
	}

	public MemberView acceptInvitation(UUID invitationId, UUID userId) {
		CommunityInvitation invitation = myPending(invitationId, userId);
		Community c = communities.findById(invitation.getCommunityId()).orElseThrow(CommunityAccess::notFound);
		return join(c.getSlug(), userId);
	}

	public void declineInvitation(UUID invitationId, UUID userId) {
		myPending(invitationId, userId).close(InvitationStatus.DECLINED, clock.instant());
	}

	public void revokeInvitation(UUID invitationId, UUID actorId) {
		CommunityInvitation invitation = invitations.findById(invitationId)
			.filter(CommunityInvitation::isPending)
			.orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitation introuvable."));
		Community c = communities.findById(invitation.getCommunityId()).orElseThrow(CommunityAccess::notFound);
		if (!invitation.getInviterId().equals(actorId)) {
			access.requireManager(c, actorId);
		}
		invitation.close(InvitationStatus.REVOKED, clock.instant());
	}

	// --- interne ---

	private MemberView activate(Community c, CommunityMember member) {
		member.activate(clock.instant());
		communities.addMembers(c.getId(), 1);
		return CommunityService.memberView(member, access.people());
	}

	private CommunityInvitation myPending(UUID invitationId, UUID userId) {
		return invitations.findById(invitationId)
			.filter(i -> i.getInviteeId().equals(userId) && i.isPending())
			.orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitation introuvable."));
	}

	private CommunityMember load(Community c, UUID userId) {
		return members.findByCommunityIdAndUserId(c.getId(), userId)
			.orElseThrow(() -> ApiException.notFound("MEMBER_NOT_FOUND", "Membre introuvable dans cette communauté."));
	}

	List<UUID> managerIds(Community c) {
		return members
			.findByCommunityIdAndStatusAndRoleIn(c.getId(), MemberStatus.ACTIVE,
					EnumSet.of(MemberRole.OWNER, MemberRole.MODERATOR))
			.stream()
			.map(CommunityMember::getUserId)
			.toList();
	}

	private InvitationView invitationView(CommunityInvitation i, Community c) {
		CommunityAccess.People people = access.people();
		return new InvitationView(i.getId(), CommunityService.ref(c), people.get(i.getInviterId()),
				people.get(i.getInviteeId()), i.getStatus().name(), i.getCreatedAt());
	}

}
