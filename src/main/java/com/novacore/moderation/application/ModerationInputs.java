package com.novacore.moderation.application;

import java.util.UUID;

public final class ModerationInputs {

	private ModerationInputs() {
	}

	public record ReportInput(String targetType, UUID targetId, String reason, String details) {
	}

	/**
	 * Décision sur un dossier : au moins une mesure parmi le retrait du contenu, l'avertissement et la
	 * suspension de l'auteur. {@code suspendDays} et {@code suspendPermanently} sont exclusifs.
	 */
	public record Decision(boolean removeContent, boolean warnAuthor, Integer suspendDays,
			boolean suspendPermanently, String note) {
	}

	public record Suspension(Integer days, boolean permanent, String reason) {
	}

}
