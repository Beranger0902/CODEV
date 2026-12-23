package com.novacore.moderation;

import java.util.UUID;

/**
 * État d'un contenu signalé, fourni par le module qui le possède.
 *
 * @param authorId auteur ou responsable du contenu (destinataire d'éventuelles sanctions)
 * @param hidden déjà masqué par la modération
 * @param removable la modération peut le retirer (supprimer ou masquer)
 * @param restorable la modération peut annuler un masquage
 * @param scopeId espace dont les responsables traitent aussi les signalements (une communauté), sinon null
 */
public record ContentSnapshot(UUID authorId, String title, String excerpt, boolean hidden, boolean removable,
		boolean restorable, UUID scopeId) {

	/** Contenu hors de tout espace délégué : seule l'équipe de modération le traite. */
	public ContentSnapshot(UUID authorId, String title, String excerpt, boolean hidden, boolean removable,
			boolean restorable) {
		this(authorId, title, excerpt, hidden, removable, restorable, null);
	}

}
