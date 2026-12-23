package com.novacore.community.domain;

public enum MemberRole {

	/** Responsable : un seul, contrôle total. */
	OWNER,

	/** Modérateur : gère les membres et les contenus. */
	MODERATOR,

	MEMBER;

	public boolean canManage() {
		return this == OWNER || this == MODERATOR;
	}

}
