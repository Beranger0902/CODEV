package com.novacore.feed.application;

import java.util.UUID;

/** Lecteur d'une page du fil : anonyme ({@code id} nul), membre, ou modérateur. */
public record Viewer(UUID id, boolean moderator) {

	public static final Viewer ANONYMOUS = new Viewer(null, false);

	public boolean isAuthenticated() {
		return id != null;
	}

	public boolean is(UUID userId) {
		return id != null && id.equals(userId);
	}

}
