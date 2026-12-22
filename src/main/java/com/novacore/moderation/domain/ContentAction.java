package com.novacore.moderation.domain;

/** Ce que la décision a fait du contenu signalé. */
public enum ContentAction {

	DELETED,

	HIDDEN,

	/** Masquage annulé après coup. */
	RESTORED

}
