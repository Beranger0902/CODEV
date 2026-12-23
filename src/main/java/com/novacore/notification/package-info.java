/**
 * Notifications et e-mails (catalogue §9) : centre de notifications internes et envoi d'e-mails.
 * API publique : {@link com.novacore.notification.Notifier}, {@link com.novacore.notification.MailService}.
 * Ce module ne dépend d'aucun module métier : ce sont eux qui l'appellent.
 */
@ApplicationModule(displayName = "Notifications")
package com.novacore.notification;

import org.springframework.modulith.ApplicationModule;
