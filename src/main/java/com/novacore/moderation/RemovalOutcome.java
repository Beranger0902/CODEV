package com.novacore.moderation;

/** Effet d'un retrait de contenu par la modération. */
public enum RemovalOutcome {

	/** Supprimé définitivement (questions, réponses, commentaires). */
	DELETED,

	/** Masqué, réversible (projets). */
	HIDDEN

}
