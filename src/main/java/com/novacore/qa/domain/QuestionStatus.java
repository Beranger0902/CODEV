package com.novacore.qa.domain;

public enum QuestionStatus {

	/** En attente d'une solution. */
	OPEN,

	/** L'auteur a accepté une réponse. */
	RESOLVED,

	/** Fermée (par l'auteur ou un modérateur) : consultable, mais n'accepte plus de réponses. */
	CLOSED

}
