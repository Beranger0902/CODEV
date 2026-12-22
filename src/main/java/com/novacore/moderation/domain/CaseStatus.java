package com.novacore.moderation.domain;

public enum CaseStatus {

	/** Signalements en attente de décision. */
	OPEN,

	/** Une mesure a été prise (retrait, avertissement, suspension). */
	RESOLVED,

	/** Classé sans suite : pas d'infraction constatée. */
	DISMISSED

}
