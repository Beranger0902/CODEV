package com.novacore.moderation;

import java.util.UUID;

/**
 * État d'un contenu signalé, fourni par le module qui le possède.
 *
 * @param authorId auteur ou responsable du contenu (destinataire d'éventuelles sanctions)
 * @param hidden déjà masqué par la modération
 * @param removable la modération peut le retirer (supprimer ou masquer)
 * @param restorable la modération peut annuler un masquage
 */
public record ContentSnapshot(UUID authorId, String title, String excerpt, boolean hidden, boolean removable,
		boolean restorable) {
}
