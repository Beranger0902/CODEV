package com.novacore.identity;

import java.util.UUID;

/**
 * Événement publié quand un compte est définitivement supprimé (anonymisé) au terme du délai de grâce.
 * Les modules qui détiennent des données personnelles du compte les effacent en l'écoutant.
 */
public record AccountDeleted(UUID userId) {
}
