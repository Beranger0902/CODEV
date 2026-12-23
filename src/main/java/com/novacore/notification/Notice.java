package com.novacore.notification;

import java.util.UUID;

/**
 * Notification interne à remettre à un membre.
 *
 * @param actorId membre à l'origine de l'événement (null pour la plateforme) ; on ne notifie jamais
 * quelqu'un de sa propre action
 * @param type code stable exploitable par le frontend (QA_ANSWER, TASK_ASSIGNED…)
 * @param link chemin du frontend vers l'objet concerné
 */
public record Notice(UUID recipientId, UUID actorId, String type, String title, String message, String link) {
}
