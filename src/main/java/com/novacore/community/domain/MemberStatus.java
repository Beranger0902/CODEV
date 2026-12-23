package com.novacore.community.domain;

public enum MemberStatus {

	ACTIVE,

	/** Demande d'adhésion en attente de validation. */
	PENDING,

	/** Exclu : ne peut plus rejoindre ni publier. */
	BANNED

}
