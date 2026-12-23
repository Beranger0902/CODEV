package com.novacore.messaging.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param messagesPerDay messages envoyés par membre sur 24 h
 * @param newConversationsPerDay nouveaux interlocuteurs contactés par membre sur 24 h
 */
@ConfigurationProperties("novacore.messaging")
public record MessagingLimits(int messagesPerDay, int newConversationsPerDay) {
}
