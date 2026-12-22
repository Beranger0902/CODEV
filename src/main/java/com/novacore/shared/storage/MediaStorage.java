package com.novacore.shared.storage;

import java.util.Optional;

/**
 * Stockage des fichiers téléversés (photos, documents), séparé de la base et du répertoire public.
 * Les clés sont toujours générées par l'application ({@link #newKey(String, String)}), jamais fournies par
 * l'utilisateur. Implémentation locale aujourd'hui ; un stockage objet compatible S3 la remplacera.
 */
public interface MediaStorage {

	/** Nouvelle clé aléatoire, rangée sous {@code folder} (ex. « avatars »), avec l'extension donnée. */
	String newKey(String folder, String extension);

	void put(String key, byte[] content);

	Optional<StoredFile> get(String key);

	/** Sans effet si la clé n'existe pas. */
	void delete(String key);

	record StoredFile(byte[] content, String contentType) {
	}

}
