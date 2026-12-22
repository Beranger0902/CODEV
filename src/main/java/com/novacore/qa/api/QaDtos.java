package com.novacore.qa.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class QaDtos {

	private QaDtos() {
	}

	record QuestionRequest(
			@NotBlank(message = "Le titre est obligatoire.")
			@Size(min = 10, max = 200, message = "Le titre doit faire entre 10 et 200 caractères.") String title,
			@NotBlank(message = "La description est obligatoire.")
			@Size(min = 20, max = 10000, message = "La description doit faire entre 20 et 10 000 caractères.") String body,
			@Size(max = 10000) String codeSnippet,
			@Size(max = 5000) String errorMessage,
			@Size(max = 1000) String expectedResult,
			@Size(max = 2000) String attempts,
			@NotEmpty(message = "Indiquez au moins une technologie.") List<UUID> technologyIds,
			List<String> tags,
			String category) {
	}

	record AnswerRequest(
			@NotBlank(message = "La réponse est obligatoire.") @Size(max = 10000) String body,
			@Size(max = 300) String sourceUrl) {
	}

	record CommentRequest(
			@NotBlank(message = "Le commentaire est vide.") @Size(max = 1000) String body) {
	}

	record CloseRequest(@Size(max = 300) String reason) {
	}

	/** 1 = vote positif, -1 = vote négatif, 0 = retrait du vote. */
	record VoteRequest(@NotNull(message = "Le vote est obligatoire.") @Min(-1) @Max(1) Integer direction) {
	}

}
