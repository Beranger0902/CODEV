package com.novacore.shared.web;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Plafonds par adresse IP (fenêtres fixes). Les valeurs par défaut visent la production ; le profil dev
 * les relève pour les scénarios de test qui créent beaucoup de comptes depuis la même machine.
 *
 * @param globalPerMinute toutes les requêtes de l'API
 * @param loginPerMinute tentatives de connexion (le verrouillage par compte s'y ajoute)
 * @param registerPerHour inscriptions
 * @param emailPerHour demandes qui envoient un e-mail (mot de passe oublié, renvoi de vérification)
 * @param tokenPerHour soumissions de jetons reçus par e-mail (vérification, réinitialisation, changement d'adresse)
 * @param refreshPerMinute renouvellements de jeton
 */
@ConfigurationProperties("novacore.rate-limit")
public record RateLimitProperties(boolean enabled, int globalPerMinute, int loginPerMinute, int registerPerHour,
		int emailPerHour, int tokenPerHour, int refreshPerMinute) {
}
