package com.novacore.feed.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param linkPreviewEnabled le serveur va chercher l'aperçu des liens publiés
 * @param postsPerDay publications (brouillons compris) par membre sur 24 h
 * @param commentsPerDay commentaires par membre sur 24 h
 * @param imagesPerDay images téléversées par membre sur 24 h
 */
@ConfigurationProperties("novacore.feed")
public record FeedProperties(boolean linkPreviewEnabled, int postsPerDay, int commentsPerDay, int imagesPerDay) {
}
