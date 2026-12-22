package com.novacore.qa.application;

import java.util.UUID;

/**
 * Personne qui consulte ou agit : membre connecté (avec son éventuel rôle de modération) ou visiteur.
 *
 * @param id identifiant du compte, null pour un visiteur anonyme
 * @param moderator true pour un MODERATOR ou un ADMIN
 */
public record Viewer(UUID id, boolean moderator) {

	public static final Viewer ANONYMOUS = new Viewer(null, false);

	public boolean isAuthenticated() {
		return id != null;
	}

	public boolean is(UUID userId) {
		return id != null && id.equals(userId);
	}

}
