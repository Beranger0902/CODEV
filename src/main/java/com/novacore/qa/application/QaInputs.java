package com.novacore.qa.application;

import java.util.List;
import java.util.UUID;

public final class QaInputs {

	private QaInputs() {
	}

	/**
	 * @param attempts ce que l'auteur a déjà essayé
	 * @param tags mots-clés libres (normalisés en minuscules, 5 au plus)
	 * @param category nature de la question (OTHER si absente)
	 */
	public record QuestionInput(String title, String body, String codeSnippet, String errorMessage,
			String expectedResult, String attempts, List<UUID> technologyIds, List<String> tags, String category) {
	}

	public record AnswerInput(String body, String sourceUrl) {
	}

}
