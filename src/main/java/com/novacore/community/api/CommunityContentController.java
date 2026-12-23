package com.novacore.community.api;

import java.util.List;
import java.util.UUID;

import com.novacore.community.application.CommunityContentService;
import com.novacore.community.application.CommunityContentService.PostInput;
import com.novacore.community.application.CommunityViews.ActivityItem;
import com.novacore.community.application.CommunityViews.CommentView;
import com.novacore.community.application.CommunityViews.PostView;
import com.novacore.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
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

/** Publications, commentaires, annonces et activité des communautés. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Communautés")
class CommunityContentController {

	private final CommunityContentService content;

	CommunityContentController(CommunityContentService content) {
		this.content = content;
	}

	record PostRequest(String kind,
			@NotBlank(message = "Le titre est obligatoire.") @Size(min = 3, max = 200) String title,
			@Size(max = 10000) String body, @Size(max = 500) String linkUrl) {
	}

	record CommentRequest(@NotBlank(message = "Le commentaire est vide.") @Size(max = 2000) String body) {
	}

	@Operation(summary = "Publications (annonces épinglées d'abord ; kind = DISCUSSION, RESOURCE, ANNOUNCEMENT)")
	@GetMapping("/communities/{slug}/posts")
	Page<PostView> posts(@PathVariable String slug, @AuthenticationPrincipal @Nullable Jwt jwt,
			@RequestParam(required = false) String kind, @PageableDefault(size = 20) Pageable pageable) {
		return content.posts(slug, CommunityController.viewer(jwt), kind, pageable);
	}

	@Operation(summary = "Publier dans la communauté (membres ; annonces réservées aux responsables)")
	@PostMapping("/communities/{slug}/posts")
	@ResponseStatus(HttpStatus.CREATED)
	PostView publish(@AuthenticationPrincipal Jwt jwt, @PathVariable String slug, @Valid @RequestBody PostRequest r) {
		return content.publish(slug, CurrentUser.id(jwt), new PostInput(r.kind(), r.title(), r.body(), r.linkUrl()));
	}

	@Operation(summary = "Activité récente : adhésions, publications, commentaires")
	@GetMapping("/communities/{slug}/activity")
	List<ActivityItem> activity(@PathVariable String slug, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return content.activity(slug, CommunityController.viewer(jwt));
	}

	@Operation(summary = "Modifier sa publication")
	@PutMapping("/community-posts/{id}")
	PostView edit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody PostRequest r) {
		return content.edit(id, CurrentUser.id(jwt), new PostInput(r.kind(), r.title(), r.body(), r.linkUrl()));
	}

	@Operation(summary = "Supprimer une publication (auteur ou responsable)")
	@DeleteMapping("/community-posts/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		content.delete(id, CurrentUser.id(jwt));
	}

	@Operation(summary = "Épingler une publication (responsables, 3 au plus)")
	@PutMapping("/community-posts/{id}/pin")
	PostView pin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return content.pin(id, CurrentUser.id(jwt), true);
	}

	@Operation(summary = "Désépingler une publication")
	@DeleteMapping("/community-posts/{id}/pin")
	PostView unpin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return content.pin(id, CurrentUser.id(jwt), false);
	}

	@Operation(summary = "Commentaires d'une publication")
	@GetMapping("/community-posts/{id}/comments")
	Page<CommentView> comments(@PathVariable UUID id, @AuthenticationPrincipal @Nullable Jwt jwt,
			@PageableDefault(size = 50) Pageable pageable) {
		return content.comments(id, CommunityController.viewer(jwt), pageable);
	}

	@Operation(summary = "Commenter (membres)")
	@PostMapping("/community-posts/{id}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	CommentView comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody CommentRequest r) {
		return content.comment(id, CurrentUser.id(jwt), r.body());
	}

	@Operation(summary = "Modifier son commentaire")
	@PutMapping("/community-comments/{id}")
	CommentView editComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody CommentRequest r) {
		return content.editComment(id, CurrentUser.id(jwt), r.body());
	}

	@Operation(summary = "Supprimer un commentaire (auteur ou responsable)")
	@DeleteMapping("/community-comments/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		content.deleteComment(id, CurrentUser.id(jwt));
	}

}
