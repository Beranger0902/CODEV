package com.novacore.moderation.api;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

final class ModerationDtos {

	private ModerationDtos() {
	}

	record ReportRequest(
			@NotBlank(message = "Le type de contenu est obligatoire.") String targetType,
			@NotNull(message = "Le contenu signalé est obligatoire.") UUID targetId,
			@NotBlank(message = "Le motif est obligatoire.") String reason,
			@Size(max = 1000, message = "Les précisions sont trop longues (1000 caractères maximum).") String details) {
	}

	record DismissRequest(@Size(max = 1000) String note) {
	}

	/** Cases à cocher facultatives : un champ absent vaut false (Jackson 3 refuse null pour un primitif). */
	record DecisionRequest(Boolean removeContent, Boolean warnAuthor,
			@Positive(message = "La durée de suspension doit être positive.") Integer suspendDays,
			Boolean suspendPermanently,
			@NotBlank(message = "Motivez la décision.") @Size(max = 1000) String note) {
	}

	record SuspensionRequest(@Positive(message = "La durée de suspension doit être positive.") Integer days,
			Boolean permanent,
			@NotBlank(message = "Le motif est obligatoire.") @Size(max = 500) String reason) {
	}

}
