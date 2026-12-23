package com.novacore.project.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.project.application.ProjectViews.DeliverableView;
import com.novacore.project.domain.DocumentKind;
import com.novacore.project.domain.InvitationStatus;
import com.novacore.project.domain.MemberRole;
import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectDeliverable;
import com.novacore.project.domain.ProjectDeliverableRepository;
import com.novacore.project.domain.ProjectDocument;
import com.novacore.project.domain.ProjectDocumentRepository;
import com.novacore.project.domain.ProjectInvitation;
import com.novacore.project.domain.ProjectInvitationRepository;
import com.novacore.project.domain.ProjectRepository;
import com.novacore.project.domain.ProjectRole;
import com.novacore.project.domain.ProjectThread;
import com.novacore.project.domain.ProjectThreadComment;
import com.novacore.project.domain.ProjectThreadCommentRepository;
import com.novacore.project.domain.ProjectThreadRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Collaboration d'équipe (catalogue §7) : livrables publics, invitations, espace de discussion et documents
 * de référence réservés aux membres.
 */
@Service
@Transactional
public class ProjectCollaborationService {

	private static final int MAX_DELIVERABLES = 30;

	private final ProjectService projects;

	private final ProjectRepository projectRepository;

	private final ProjectDeliverableRepository deliverables;

	private final ProjectInvitationRepository invitations;

	private final ProjectThreadRepository threads;

	private final ProjectThreadCommentRepository comments;

	private final ProjectDocumentRepository documents;

	private final ProjectAssembler assembler;

	private final Accounts accounts;

	private final Notifier notifier;

	private final AuditLogger audit;

	private final Clock clock;

	ProjectCollaborationService(ProjectService projects, ProjectRepository projectRepository,
			ProjectDeliverableRepository deliverables, ProjectInvitationRepository invitations,
			ProjectThreadRepository threads, ProjectThreadCommentRepository comments, ProjectDocumentRepository documents,
			ProjectAssembler assembler, Accounts accounts, Notifier notifier, AuditLogger audit, Clock clock) {
		this.projects = projects;
		this.projectRepository = projectRepository;
		this.deliverables = deliverables;
		this.invitations = invitations;
		this.threads = threads;
		this.comments = comments;
		this.documents = documents;
		this.assembler = assembler;
		this.accounts = accounts;
		this.notifier = notifier;
		this.audit = audit;
		this.clock = clock;
	}

	// --- livrables ---

	/** Remplace la liste des livrables (responsables), dans l'ordre fourni. */
	public List<DeliverableView> replaceDeliverables(UUID projectId, UUID actorId, List<DeliverableInput> inputs) {
		Project project = projects.loadManageable(projectId, actorId);
		List<DeliverableInput> list = inputs == null ? List.of() : inputs;
		if (list.size() > MAX_DELIVERABLES) {
			throw ApiException.badRequest("TOO_MANY_DELIVERABLES", "Pas plus de " + MAX_DELIVERABLES + " livrables.");
		}
		List<ProjectDeliverable> items = new ArrayList<>();
		int order = 0;
		LocalDate today = LocalDate.now(clock);
		for (DeliverableInput in : list) {
			if (in.deliveredOn() != null && in.deliveredOn().isAfter(today)) {
				throw ApiException.badRequest("INVALID_DATES", "Un livrable ne peut pas être livré dans le futur.");
			}
			items.add(new ProjectDeliverable(project.getId(), text(in.title(), 150, true, "INVALID_DELIVERABLE", "Le titre"),
					linkOrNull(in.url()), text(in.description(), 1000, false, "INVALID_DELIVERABLE", "La description"),
					in.deliveredOn(), order++));
		}
		deliverables.deleteAllOf(project.getId());
		deliverables.saveAll(items);
		deliverables.flush();
		return assembler.deliverables(project.getId());
	}

	// --- invitations ---

	public InvitationView invite(UUID projectId, UUID actorId, String username, UUID roleId, String message) {
		Project project = projects.loadManageable(projectId, actorId);
		AccountSummary invitee = accounts.findByUsername(username == null ? "" : username)
			.filter(AccountSummary::active)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
		if (project.isMember(invitee.id())) {
			throw ApiException.conflict("ALREADY_MEMBER", "Ce membre fait déjà partie de l'équipe.");
		}
		if (project.isFull()) {
			throw ApiException.conflict("TEAM_FULL", "L'équipe a atteint sa taille maximale.");
		}
		if (roleId != null && project.getRoles().stream().noneMatch(r -> r.getId().equals(roleId))) {
			throw ApiException.badRequest("UNKNOWN_ROLE", "Le rôle visé n'existe pas dans ce projet.");
		}
		ProjectInvitation invitation = invitations
			.findByProjectIdAndInviteeIdAndStatus(projectId, invitee.id(), InvitationStatus.PENDING)
			.orElseGet(() -> {
				ProjectInvitation created = invitations.save(new ProjectInvitation(projectId, actorId, invitee.id(),
						roleId, text(message, 1000, false, "INVALID_MESSAGE", "Le message"), clock.instant()));
				notifier.notify(new Notice(invitee.id(), actorId, "PROJECT_INVITATION",
						"Invitation à rejoindre un projet", project.getName(), "/projects/" + projectId));
				return created;
			});
		return invitationView(invitation, project, new People());
	}

	@Transactional(readOnly = true)
	public List<InvitationView> myInvitations(UUID userId) {
		People people = new People();
		return invitations.findByInviteeIdAndStatusOrderByCreatedAtDesc(userId, InvitationStatus.PENDING)
			.stream()
			.map(i -> projectRepository.findById(i.getProjectId()).map(p -> invitationView(i, p, people)))
			.flatMap(Optional::stream)
			.toList();
	}

	@Transactional(readOnly = true)
	public List<InvitationView> pendingInvitations(UUID projectId, UUID actorId) {
		Project project = projects.loadManageable(projectId, actorId);
		People people = new People();
		return invitations.findByProjectIdAndStatusOrderByCreatedAtDesc(projectId, InvitationStatus.PENDING)
			.stream()
			.map(i -> invitationView(i, project, people))
			.toList();
	}

	/** Acceptée : le membre rejoint l'équipe comme contributeur (si elle n'est pas complète entre-temps). */
	public void acceptInvitation(UUID invitationId, UUID userId, ClientInfo client) {
		ProjectInvitation invitation = myPending(invitationId, userId);
		Project project = projectRepository.findById(invitation.getProjectId())
			.orElseThrow(() -> ApiException.notFound("PROJECT_NOT_FOUND", "Projet introuvable."));
		if (!project.isMember(userId)) {
			if (project.isFull()) {
				throw ApiException.conflict("TEAM_FULL", "L'équipe a atteint sa taille maximale.");
			}
			project.addMember(userId, MemberRole.CONTRIBUTOR, clock.instant());
		}
		invitation.close(InvitationStatus.ACCEPTED, clock.instant());
		audit.record(userId, "PROJECT_INVITATION_ACCEPTED", "PROJECT", project.getId(), client);
		notifier.notify(new Notice(invitation.getInviterId(), userId, "PROJECT_INVITATION_ACCEPTED",
				"Invitation acceptée", project.getName(), "/projects/" + project.getId()));
	}

	public void declineInvitation(UUID invitationId, UUID userId) {
		myPending(invitationId, userId).close(InvitationStatus.DECLINED, clock.instant());
	}

	public void revokeInvitation(UUID invitationId, UUID actorId) {
		ProjectInvitation invitation = invitations.findById(invitationId)
			.filter(ProjectInvitation::isPending)
			.orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitation introuvable."));
		projects.loadManageable(invitation.getProjectId(), actorId);
		invitation.close(InvitationStatus.REVOKED, clock.instant());
	}

	// --- espace de discussion (membres) ---

	@Transactional(readOnly = true)
	public Page<ThreadView> threads(UUID projectId, UUID actorId, Pageable pageable) {
		projects.loadForMember(projectId, actorId);
		People people = new People();
		return threads.findByProjectIdOrderByLastActivityAtDesc(projectId, pageable).map(t -> view(t, actorId, people));
	}

	public ThreadView startThread(UUID projectId, UUID actorId, String title, String body) {
		Project project = projects.loadForMember(projectId, actorId);
		ProjectThread thread = threads.save(new ProjectThread(project.getId(), actorId,
				text(title, 200, true, "INVALID_TITLE", "Le titre"), text(body, 10000, false, "INVALID_BODY", "Le texte"),
				clock.instant()));
		return view(thread, actorId, new People());
	}

	public ThreadView editThread(UUID threadId, UUID actorId, String title, String body) {
		ProjectThread thread = loadThread(threadId, actorId);
		if (!thread.getAuthorId().equals(actorId)) {
			throw ApiException.forbidden("NOT_THREAD_AUTHOR", "Seul l'auteur peut modifier ce fil.");
		}
		thread.edit(text(title, 200, true, "INVALID_TITLE", "Le titre"),
				text(body, 10000, false, "INVALID_BODY", "Le texte"), clock.instant());
		return view(thread, actorId, new People());
	}

	public void deleteThread(UUID threadId, UUID actorId) {
		ProjectThread thread = loadThread(threadId, actorId);
		if (!thread.getAuthorId().equals(actorId)) {
			projects.loadManageable(thread.getProjectId(), actorId);
		}
		threads.delete(thread);
	}

	@Transactional(readOnly = true)
	public Page<ThreadCommentView> threadComments(UUID threadId, UUID actorId, Pageable pageable) {
		ProjectThread thread = loadThread(threadId, actorId);
		boolean manager = projectRepository.findById(thread.getProjectId()).map(p -> p.canManage(actorId)).orElse(false);
		People people = new People();
		return comments.findByThreadIdOrderByCreatedAtAsc(threadId, pageable)
			.map(c -> commentView(c, actorId, manager, people));
	}

	public ThreadCommentView comment(UUID threadId, UUID actorId, String body) {
		ProjectThread thread = loadThread(threadId, actorId);
		Instant now = clock.instant();
		ProjectThreadComment comment = comments.save(new ProjectThreadComment(threadId, actorId,
				text(body, 4000, true, "INVALID_COMMENT", "Le commentaire"), now));
		threads.addComments(threadId, 1, now);
		notifier.notify(new Notice(thread.getAuthorId(), actorId, "PROJECT_THREAD_COMMENT",
				"Nouveau commentaire dans la discussion", thread.getTitle(),
				"/projects/" + thread.getProjectId() + "/threads/" + threadId));
		return commentView(comment, actorId, false, new People());
	}

	public void deleteComment(UUID commentId, UUID actorId) {
		ProjectThreadComment comment = comments.findById(commentId)
			.orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Commentaire introuvable."));
		ProjectThread thread = loadThread(comment.getThreadId(), actorId);
		if (!comment.getAuthorId().equals(actorId)) {
			projects.loadManageable(thread.getProjectId(), actorId);
		}
		comments.delete(comment);
		threads.addComments(thread.getId(), -1, thread.getLastActivityAt());
	}

	// --- documents de référence (membres) ---

	@Transactional(readOnly = true)
	public List<DocumentView> documents(UUID projectId, UUID actorId, String kind) {
		Project project = projects.loadForMember(projectId, actorId);
		People people = new People();
		List<ProjectDocument> list = StringUtils.hasText(kind)
				? documents.findByProjectIdAndKindOrderByCreatedAtDesc(projectId, parseKind(kind))
				: documents.findByProjectIdOrderByCreatedAtDesc(projectId);
		return list.stream().map(d -> documentView(d, actorId, project.canManage(actorId), people)).toList();
	}

	public DocumentView addDocument(UUID projectId, UUID actorId, String title, String url, String kind) {
		Project project = projects.loadForMember(projectId, actorId);
		String link = linkOrNull(url);
		if (link == null) {
			throw ApiException.badRequest("INVALID_URL", "Le lien du document est obligatoire.");
		}
		ProjectDocument document = documents.save(new ProjectDocument(projectId,
				text(title, 150, true, "INVALID_TITLE", "Le titre"), link,
				StringUtils.hasText(kind) ? parseKind(kind) : DocumentKind.OTHER, actorId, clock.instant()));
		return documentView(document, actorId, project.canManage(actorId), new People());
	}

	public void deleteDocument(UUID documentId, UUID actorId) {
		ProjectDocument document = documents.findById(documentId)
			.orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", "Document introuvable."));
		projects.loadForMember(document.getProjectId(), actorId);
		if (!document.getAddedBy().equals(actorId)) {
			projects.loadManageable(document.getProjectId(), actorId);
		}
		documents.delete(document);
	}

	// --- interne ---

	private ProjectThread loadThread(UUID threadId, UUID actorId) {
		ProjectThread thread = threads.findById(threadId)
			.orElseThrow(() -> ApiException.notFound("THREAD_NOT_FOUND", "Discussion introuvable."));
		projects.loadForMember(thread.getProjectId(), actorId);
		return thread;
	}

	private ProjectInvitation myPending(UUID invitationId, UUID userId) {
		return invitations.findById(invitationId)
			.filter(i -> i.getInviteeId().equals(userId) && i.isPending())
			.orElseThrow(() -> ApiException.notFound("INVITATION_NOT_FOUND", "Invitation introuvable."));
	}

	private InvitationView invitationView(ProjectInvitation i, Project project, People people) {
		String roleTitle = i.getRoleId() == null ? null
				: project.getRoles().stream().filter(r -> r.getId().equals(i.getRoleId())).map(ProjectRole::getTitle)
					.findFirst().orElse(null);
		return new InvitationView(i.getId(), project.getId(), project.getName(), people.get(i.getInviterId()),
				people.get(i.getInviteeId()), roleTitle, i.getMessage(), i.getStatus().name(), i.getCreatedAt());
	}

	private ThreadView view(ProjectThread t, UUID actorId, People people) {
		return new ThreadView(t.getId(), t.getProjectId(), t.getTitle(), t.getBody(), people.get(t.getAuthorId()),
				t.getCommentCount(), t.getCreatedAt(), t.getLastActivityAt(), t.getEditedAt(),
				t.getAuthorId().equals(actorId));
	}

	private ThreadCommentView commentView(ProjectThreadComment c, UUID actorId, boolean manager, People people) {
		boolean own = c.getAuthorId().equals(actorId);
		return new ThreadCommentView(c.getId(), c.getThreadId(), people.get(c.getAuthorId()), c.getBody(),
				c.getCreatedAt(), c.getEditedAt(), own, own || manager);
	}

	private DocumentView documentView(ProjectDocument d, UUID actorId, boolean manager, People people) {
		return new DocumentView(d.getId(), d.getTitle(), d.getUrl(), d.getKind().name(), people.get(d.getAddedBy()),
				d.getCreatedAt(), manager || d.getAddedBy().equals(actorId));
	}

	private static DocumentKind parseKind(String kind) {
		try {
			return DocumentKind.valueOf(kind.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.badRequest("INVALID_KIND", "Type de document invalide : " + kind);
		}
	}

	private static String text(String value, int max, boolean required, String code, String label) {
		if (!StringUtils.hasText(value)) {
			if (required) {
				throw ApiException.badRequest(code, label + " est obligatoire.");
			}
			return null;
		}
		String clean = value.strip();
		if (clean.length() > max) {
			throw ApiException.badRequest(code, label + " est trop long (" + max + " caractères maximum).");
		}
		return clean;
	}

	private static String linkOrNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String url = value.strip();
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
			if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null && url.length() <= 500) {
				return url;
			}
		}
		catch (URISyntaxException ex) {
			// traité ci-dessous
		}
		throw ApiException.badRequest("INVALID_URL", "Le lien doit être une adresse http(s) valide.");
	}

	/** Comptes affichés, avec un cache le temps d'une requête. */
	private final class People {

		private final Map<UUID, PersonRef> cache = new HashMap<>();

		PersonRef get(UUID id) {
			return cache.computeIfAbsent(id, key -> accounts.findById(key)
				.map(a -> new PersonRef(a.id(), a.username(), a.displayName()))
				.orElse(new PersonRef(key, null, "Compte supprimé")));
		}

	}

	public record DeliverableInput(String title, String url, String description, LocalDate deliveredOn) {
	}

	public record PersonRef(UUID id, String username, String displayName) {
	}

	public record InvitationView(UUID id, UUID projectId, String projectName, PersonRef inviter, PersonRef invitee,
			String roleTitle, String message, String status, Instant createdAt) {
	}

	public record ThreadView(UUID id, UUID projectId, String title, String body, PersonRef author, int commentCount,
			Instant createdAt, Instant lastActivityAt, Instant editedAt, boolean canEdit) {
	}

	public record ThreadCommentView(UUID id, UUID threadId, PersonRef author, String body, Instant createdAt,
			Instant editedAt, boolean canEdit, boolean canDelete) {
	}

	public record DocumentView(UUID id, String title, String url, String kind, PersonRef addedBy, Instant createdAt,
			boolean canDelete) {
	}

}
