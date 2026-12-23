package com.novacore.moderation.domain;

/** Motifs de signalement proposés aux membres. */
public enum ReportReason {

	SPAM,

	HARASSMENT,

	HATE,

	INAPPROPRIATE,

	MISINFORMATION,

	PLAGIARISM,

	/** Atteinte aux droits d'auteur d'un tiers (œuvre reprise sans autorisation) ; précisions obligatoires. */
	COPYRIGHT,

	/** Précisions obligatoires. */
	OTHER

}
