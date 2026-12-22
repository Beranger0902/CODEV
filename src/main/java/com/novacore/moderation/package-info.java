/**
 * Modération (espace transverse) : signalements des membres regroupés en dossiers, file de traitement,
 * décisions motivées (classement, retrait ou masquage, avertissement, suspension) et sanctions de comptes.
 * <p>
 * Les modules de contenu (qa, project, profile) se rendent signalables en implémentant
 * {@link com.novacore.moderation.ReportableContent} : ce module ne dépend d'aucun d'eux.
 */
@ApplicationModule(displayName = "Modération")
package com.novacore.moderation;

import org.springframework.modulith.ApplicationModule;
