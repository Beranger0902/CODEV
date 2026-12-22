package com.novacore.feed.api;

import com.novacore.feed.application.Viewer;
import com.novacore.shared.security.CurrentUser;
import org.springframework.security.oauth2.jwt.Jwt;

/** Lecteur d'une requête : le jeton est facultatif sur les routes publiques. */
final class Viewers {

	private Viewers() {
	}

	static Viewer of(Jwt jwt) {
		return jwt == null ? Viewer.ANONYMOUS : new Viewer(CurrentUser.id(jwt), CurrentUser.isModerator(jwt));
	}

}
