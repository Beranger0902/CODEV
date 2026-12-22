package com.novacore.profile.application;

import java.util.List;

import com.novacore.profile.application.ProfileViews.BadgeView;

/** Accès public aux critères des badges (la logique d'attribution reste interne au module). */
public final class BadgeCatalog {

	private BadgeCatalog() {
	}

	public static List<BadgeView> all() {
		return Badges.catalog();
	}

}
