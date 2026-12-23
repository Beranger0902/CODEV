/**
 * Recherche générale (catalogue §8) : une seule requête interroge tous les modules qui exposent un
 * {@link com.novacore.search.SearchProvider}, plus les suggestions de mots-clés.
 * <p>
 * Le module ne connaît aucun contenu : chaque fournisseur applique ses propres règles de visibilité, si bien
 * qu'un contenu privé ou masqué n'apparaît jamais à quelqu'un qui n'y a pas droit.
 */
@ApplicationModule(displayName = "Recherche")
package com.novacore.search;

import org.springframework.modulith.ApplicationModule;
