package com.novacore.identity;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Point d'entrée « comptes » pour les autres modules : résolution d'un compte
 * par identifiant ou par nom d'utilisateur, sans accès aux entités internes.
 */
public interface Accounts {

	Optional<AccountSummary> findById(UUID id);

	Optional<AccountSummary> findByUsername(String username);

	/** Comptes actifs dont le nom d'utilisateur ou le nom affiché contient {@code term} (recherche). */
	List<UUID> searchActive(String term, int limit);

	/**
	 * Comptes suspendus ou désactivés : leurs contenus personnels (profil…) sortent des résultats de recherche.
	 * Les comptes non vérifiés ou supprimés n'ont pas de profil, ils ne sont pas listés.
	 */
	Set<UUID> unavailableIds();

}
