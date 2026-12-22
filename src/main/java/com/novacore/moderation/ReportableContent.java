package com.novacore.moderation;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.shared.web.ClientInfo;

/**
 * Point d'extension implémenté par chaque module de contenu pour être signalable. Le module de
 * modération découvre les implémentations (beans Spring) sans dépendre des modules concernés.
 */
public interface ReportableContent {

	Set<ReportTargetType> supportedTypes();

	/** Contenu actuel, vide s'il n'existe pas (ou plus). */
	Optional<ContentSnapshot> find(ReportTargetType type, UUID id);

	/** Retire le contenu au nom d'un modérateur (le module applique et audite l'action). */
	RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client);

	/** Annule un masquage ; seuls les contenus {@link ContentSnapshot#restorable()} le permettent. */
	default void restore(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		throw new UnsupportedOperationException("Restauration non prise en charge pour " + type);
	}

}
