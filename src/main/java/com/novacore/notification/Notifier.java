package com.novacore.notification;

import java.util.Collection;
import java.util.UUID;

/**
 * Centre de notifications, utilisé par les modules qui produisent des événements (réponses, candidatures,
 * tâches…). L'enregistrement a lieu dans la transaction de l'appelant : une action annulée ne notifie pas.
 */
public interface Notifier {

	void notify(Notice notice);

	/** Même notification pour plusieurs destinataires (l'auteur de l'action est exclu). */
	default void notifyAll(Collection<UUID> recipients, UUID actorId, String type, String title,
			String message, String link) {
		for (UUID recipient : recipients) {
			notify(new Notice(recipient, actorId, type, title, message, link));
		}
	}

	/** Compte supprimé : ses notifications (reçues ou dont il est l'auteur) sont effacées. */
	void forget(UUID userId);

}
