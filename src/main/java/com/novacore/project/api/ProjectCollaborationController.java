package com.novacore.project.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.novacore.project.application.ProjectCollaborationService;
import com.novacore.project.application.ProjectCollaborationService.DeliverableInput;
import com.novacore.project.application.ProjectCollaborationService.DocumentView;
import com.novacore.project.application.ProjectCollaborationService.InvitationView;
import com.novacore.project.application.ProjectCollaborationService.ThreadCommentView;
import com.novacore.project.application.ProjectCollaborationService.ThreadView;
import com.novacore.project.application.ProjectViews.DeliverableView;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Projets — collaboration")
class ProjectCollaborationController {

	private final ProjectCollaborationService collaboration;

	ProjectCollaborationController(ProjectCollaborationService collaboration) {
		this.collaboration = collaboration;
	}

	// --- livrables ---

	@Operation(summary = "Remplacer les livrables du projet (responsables)")
	@PutMapping("/projects/{id}/deliverables")
	List<DeliverableView> deliverables(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody DeliverablesRequest r) {
		List<DeliverableInput> inputs = r.deliverables() == null ? List.of()
				: r.deliverables()
					.stream()
					.map(d -> new DeliverableInput(d.title(), d.url(), d.description(), d.deliveredOn()))
					.toList();
		return collaboration.replaceDeliverables(id, CurrentUser.id(jwt), inputs);
	}

	// --- invitations ---

	@Operation(summary = "Inviter un membre à rejoindre le projet (responsables)")
	@PostMapping("/projects/{id}/invitations")
	@ResponseStatus(HttpStatus.CREATED)
	InvitationView invite(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody InvitationRequest r) {
		return collaboration.invite(id, CurrentUser.id(jwt), r.username(), r.roleId(), r.message());
	}

	@Operation(summary = "Invitations en attente d'un projet (responsables)")
	@GetMapping("/projects/{id}/invitations")
	List<InvitationView> pending(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return collaboration.pendingInvitations(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Mes invitations en attente")
	@GetMapping("/me/project-invitations")
	List<InvitationView> mine(@AuthenticationPrincipal Jwt jwt) {
		return collaboration.myInvitations(CurrentUser.id(jwt));
	}

	@Operation(summary = "Accepter une invitation (rejoint l'équipe comme contributeur)")
	@PostMapping("/project-invitations/{invitationId}/accept")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID invitationId, HttpServletRequest http) {
		collaboration.acceptInvitation(invitationId, CurrentUser.id(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Décliner une invitation")
	@PostMapping("/project-invitations/{invitationId}/decline")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void decline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID invitationId) {
		collaboration.declineInvitation(invitationId, CurrentUser.id(jwt));
	}

	@Operation(summary = "Retirer une invitation (responsables)")
	@DeleteMapping("/project-invitations/{invitationId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID invitationId) {
		collaboration.revokeInvitation(invitationId, CurrentUser.id(jwt));
	}

	// --- espace de discussion ---

	@Operation(summary = "Fils de discussion de l'équipe (membres)")
	@GetMapping("/projects/{id}/threads")
	Page<ThreadView> threads(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@PageableDefault(size = 20) Pageable pageable) {
		return collaboration.threads(id, CurrentUser.id(jwt), pageable);
	}

	@Operation(summary = "Ouvrir un fil de discussion (membres)")
	@PostMapping("/projects/{id}/threads")
	@ResponseStatus(HttpStatus.CREATED)
	ThreadView startThread(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody ThreadRequest r) {
		return collaboration.startThread(id, CurrentUser.id(jwt), r.title(), r.body());
	}

	@Operation(summary = "Modifier un fil (auteur)")
	@PutMapping("/project-threads/{threadId}")
	ThreadView editThread(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID threadId,
			@Valid @RequestBody ThreadRequest r) {
		return collaboration.editThread(threadId, CurrentUser.id(jwt), r.title(), r.body());
	}

	@Operation(summary = "Supprimer un fil (auteur ou responsables)")
	@DeleteMapping("/project-threads/{threadId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteThread(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID threadId) {
		collaboration.deleteThread(threadId, CurrentUser.id(jwt));
	}

	@Operation(summary = "Commentaires d'un fil (membres)")
	@GetMapping("/project-threads/{threadId}/comments")
	Page<ThreadCommentView> comments(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID threadId,
			@PageableDefault(size = 50) Pageable pageable) {
		return collaboration.threadComments(threadId, CurrentUser.id(jwt), pageable);
	}

	@Operation(summary = "Commenter un fil (membres)")
	@PostMapping("/project-threads/{threadId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	ThreadCommentView comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID threadId,
			@Valid @RequestBody CommentRequest r) {
		return collaboration.comment(threadId, CurrentUser.id(jwt), r.body());
	}

	@Operation(summary = "Supprimer un commentaire (auteur ou responsables)")
	@DeleteMapping("/project-thread-comments/{commentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID commentId) {
		collaboration.deleteComment(commentId, CurrentUser.id(jwt));
	}

	// --- documents de référence ---

	@Operation(summary = "Documents de référence (membres), filtrables par type")
	@GetMapping("/projects/{id}/documents")
	List<DocumentView> documents(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@RequestParam(required = false) String kind) {
		return collaboration.documents(id, CurrentUser.id(jwt), kind);
	}

	@Operation(summary = "Ajouter un document de référence (membres)")
	@PostMapping("/projects/{id}/documents")
	@ResponseStatus(HttpStatus.CREATED)
	DocumentView addDocument(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody DocumentRequest r) {
		return collaboration.addDocument(id, CurrentUser.id(jwt), r.title(), r.url(), r.kind());
	}

	@Operation(summary = "Supprimer un document (auteur de l'ajout ou responsables)")
	@DeleteMapping("/project-documents/{documentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteDocument(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId) {
		collaboration.deleteDocument(documentId, CurrentUser.id(jwt));
	}

	record DeliverableRequest(@NotBlank(message = "Le titre du livrable est obligatoire.") @Size(max = 150) String title,
			@Size(max = 500) String url, @Size(max = 1000) String description, LocalDate deliveredOn) {
	}

	record DeliverablesRequest(@Valid @Size(max = 30) List<DeliverableRequest> deliverables) {
	}

	record InvitationRequest(@NotBlank(message = "Le nom d'utilisateur est obligatoire.") String username, UUID roleId,
			@Size(max = 1000) String message) {
	}

	record ThreadRequest(@NotBlank(message = "Le titre est obligatoire.") @Size(max = 200) String title,
			@Size(max = 10000) String body) {
	}

	record CommentRequest(@NotBlank(message = "Le commentaire est obligatoire.") @Size(max = 4000) String body) {
	}

	record DocumentRequest(@NotBlank(message = "Le titre est obligatoire.") @Size(max = 150) String title,
			@NotBlank(message = "Le lien est obligatoire.") @Size(max = 500) String url, String kind) {
	}

}
