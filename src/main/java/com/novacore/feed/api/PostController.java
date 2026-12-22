package com.novacore.feed.api;

import java.util.UUID;

import com.novacore.feed.api.FeedDtos.CommentEditRequest;
import com.novacore.feed.api.FeedDtos.CommentRequest;
import com.novacore.feed.api.FeedDtos.PostRequest;
import com.novacore.feed.api.FeedDtos.ReactionRequest;
import com.novacore.feed.api.FeedDtos.ShareRequest;
import com.novacore.feed.application.FeedInputs.PostInput;
import com.novacore.feed.application.FeedViews.CommentView;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.application.FeedViews.ReactionSummary;
import com.novacore.feed.application.InteractionService;
import com.novacore.feed.application.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Publications et interactions (lecture publique, écriture réservée aux membres connectés). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fil d'actualité")
class PostController {

	private final PostService posts;

	private final InteractionService interactions;

	PostController(PostService posts, InteractionService interactions) {
		this.posts = posts;
		this.interactions = interactions;
	}

	@Operation(summary = "Créer une publication (brouillon, ou publiée si publish = true)")
	@PostMapping("/posts")
	@ResponseStatus(HttpStatus.CREATED)
	PostView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PostRequest r) {
		return posts.create(Viewers.of(jwt), toInput(r));
	}

	@Operation(summary = "Lire une publication (lien direct)")
	@GetMapping("/posts/{id}")
	PostView get(@PathVariable UUID id, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return posts.get(id, Viewers.of(jwt));
	}

	@Operation(summary = "Modifier sa publication")
	@PutMapping("/posts/{id}")
	PostView update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody PostRequest r) {
		return posts.update(id, Viewers.of(jwt), toInput(r));
	}

	@Operation(summary = "Publier un brouillon")
	@PostMapping("/posts/{id}/publish")
	PostView publish(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return posts.publish(id, Viewers.of(jwt));
	}

	@Operation(summary = "Supprimer sa publication")
	@DeleteMapping("/posts/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		posts.delete(id, Viewers.of(jwt));
	}

	@Operation(summary = "Partager une publication sur son fil, avec un commentaire facultatif")
	@PostMapping("/posts/{id}/share")
	@ResponseStatus(HttpStatus.CREATED)
	PostView share(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody(required = false) ShareRequest r) {
		return posts.share(id, Viewers.of(jwt), r != null ? r.comment() : null);
	}

	@Operation(summary = "Épingler sa publication sur son profil (3 au plus)")
	@PutMapping("/posts/{id}/pin")
	PostView pin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return posts.pin(id, Viewers.of(jwt));
	}

	@Operation(summary = "Désépingler sa publication")
	@DeleteMapping("/posts/{id}/pin")
	PostView unpin(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return posts.unpin(id, Viewers.of(jwt));
	}

	@Operation(summary = "Réagir (LIKE, CELEBRATE, INSIGHTFUL, SUPPORT, CURIOUS ; une réaction par membre)")
	@PutMapping("/posts/{id}/reaction")
	ReactionSummary react(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@RequestBody(required = false) ReactionRequest r) {
		return interactions.react(id, Viewers.of(jwt), r != null ? r.type() : null);
	}

	@Operation(summary = "Retirer sa réaction")
	@DeleteMapping("/posts/{id}/reaction")
	ReactionSummary unreact(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return interactions.unreact(id, Viewers.of(jwt));
	}

	@Operation(summary = "Ajouter aux favoris")
	@PutMapping("/posts/{id}/bookmark")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void bookmark(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		interactions.bookmark(id, Viewers.of(jwt));
	}

	@Operation(summary = "Retirer des favoris")
	@DeleteMapping("/posts/{id}/bookmark")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void unbookmark(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		interactions.unbookmark(id, Viewers.of(jwt));
	}

	@Operation(summary = "Commentaires d'une publication (du plus ancien au plus récent ; parentId = réponse)")
	@GetMapping("/posts/{id}/comments")
	Page<CommentView> comments(@PathVariable UUID id, @AuthenticationPrincipal @Nullable Jwt jwt,
			@PageableDefault(size = 50) Pageable pageable) {
		return interactions.comments(id, Viewers.of(jwt), pageable);
	}

	@Operation(summary = "Commenter, ou répondre à un commentaire (parentId)")
	@PostMapping("/posts/{id}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	CommentView comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody CommentRequest r) {
		return interactions.comment(id, Viewers.of(jwt), r.body(), r.parentId());
	}

	@Operation(summary = "Modifier son commentaire")
	@PutMapping("/post-comments/{commentId}")
	CommentView editComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID commentId,
			@Valid @RequestBody CommentEditRequest r) {
		return interactions.editComment(commentId, Viewers.of(jwt), r.body());
	}

	@Operation(summary = "Supprimer un commentaire (son auteur, celui de la publication ou un modérateur)")
	@DeleteMapping("/post-comments/{commentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID commentId) {
		interactions.deleteComment(commentId, Viewers.of(jwt));
	}

	private static PostInput toInput(PostRequest r) {
		return new PostInput(r.body(), r.linkUrl(), r.category(), r.visibility(), r.technologyIds(), r.imageIds(),
				r.projectId(), Boolean.TRUE.equals(r.publish()));
	}

}
