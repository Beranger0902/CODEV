package com.novacore.moderation;

/** Types de contenus signalables. Pour {@code PROFILE}, l'identifiant ciblé est celui du compte. */
public enum ReportTargetType {

	QUESTION,

	ANSWER,

	QA_COMMENT,

	PROJECT,

	PROFILE,

	POST,

	POST_COMMENT,

	/** Message privé : seul le message signalé est montré aux modérateurs. */
	MESSAGE,

	COMMUNITY,

	COMMUNITY_POST,

	COMMUNITY_COMMENT

}
