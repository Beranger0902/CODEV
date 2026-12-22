package com.novacore.identity.domain;

public enum TokenPurpose {

	EMAIL_VERIFICATION,

	PASSWORD_RESET,

	/** Confirmation d'une nouvelle adresse e-mail (envoyée à la nouvelle adresse). */
	EMAIL_CHANGE

}
