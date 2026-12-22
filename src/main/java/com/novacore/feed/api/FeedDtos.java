package com.novacore.feed.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

final class FeedDtos {

	private FeedDtos() {
	}

	/** {@code publish} absent ou false : la publication reste un brouillon. */
	record PostRequest(
			@Size(max = 5000, message = "Le texte est trop long (5000 caractères maximum).") String body,
			@Size(max = 500) String linkUrl,
			String category,
			String visibility,
			@Size(max = 5, message = "Pas plus de 5 technologies.") List<UUID> technologyIds,
			@Size(max = 4, message = "Pas plus de 4 images.") List<UUID> imageIds,
			UUID projectId,
			Boolean publish) {
	}

	record ShareRequest(@Size(max = 5000) String comment) {
	}

	record ReactionRequest(String type) {
	}

	record CommentRequest(
			@NotBlank(message = "Le commentaire est vide.")
			@Size(max = 2000, message = "Le commentaire est trop long (2000 caractères maximum).") String body,
			UUID parentId) {
	}

	record CommentEditRequest(
			@NotBlank(message = "Le commentaire est vide.")
			@Size(max = 2000, message = "Le commentaire est trop long (2000 caractères maximum).") String body) {
	}

}
