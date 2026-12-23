package com.novacore.project.domain;

/** Nature d'un document de référence de l'équipe. */
public enum DocumentKind {

	/** Cahier des charges, spécifications. */
	SPEC,

	/** Maquettes, charte graphique. */
	DESIGN,

	/** Guide de contribution, documentation technique, règles de collaboration. */
	GUIDE,

	/** Compte rendu de réunion. */
	MEETING_NOTES,

	/** Décision d'équipe documentée. */
	DECISION,

	OTHER

}
