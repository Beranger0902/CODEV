package com.novacore.feed.application;

import java.util.List;
import java.util.UUID;

public final class FeedInputs {

	private FeedInputs() {
	}

	/**
	 * Contenu d'une publication. Il faut au moins un texte, un lien, une image ou un projet ; le type
	 * (texte, lien, image, projet) en est déduit.
	 *
	 * @param imageIds images déjà téléversées par l'auteur, dans l'ordre d'affichage (4 au plus)
	 * @param publish true pour publier tout de suite, false pour garder un brouillon
	 */
	public record PostInput(String body, String linkUrl, String category, String visibility,
			List<UUID> technologyIds, List<UUID> imageIds, UUID projectId, boolean publish) {
	}

	/** Critères du fil : {@code scope} ALL (tout) ou FOLLOWING (mes abonnements et moi). */
	public record FeedQuery(String scope, String type, String category, UUID technologyId, String cursor,
			int size) {
	}

}
