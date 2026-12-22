package com.novacore.shared.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param localDir dossier des fichiers téléversés, hors de tout répertoire servi publiquement */
@ConfigurationProperties("novacore.storage")
public record StorageProperties(String localDir) {
}
