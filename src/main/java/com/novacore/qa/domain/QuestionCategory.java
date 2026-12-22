package com.novacore.qa.domain;

/** Nature de la question ; les mots-clés libres affinent ensuite le sujet. */
public enum QuestionCategory {

	BUG("Erreur ou comportement inattendu"),

	CONCEPT("Comprendre une notion"),

	DESIGN("Conception et architecture"),

	BEST_PRACTICE("Bonnes pratiques"),

	PERFORMANCE("Performance"),

	SECURITY("Sécurité"),

	TOOLING("Outils, installation et configuration"),

	OTHER("Autre");

	private final String label;

	QuestionCategory(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}
