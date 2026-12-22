package com.novacore.moderation.domain;

/** Motifs de signalement proposés aux membres. */
public enum ReportReason {

	SPAM,

	HARASSMENT,

	HATE,

	INAPPROPRIATE,

	MISINFORMATION,

	PLAGIARISM,

	/** Précisions obligatoires. */
	OTHER

}
