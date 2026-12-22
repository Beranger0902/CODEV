package com.novacore.shared.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Fichiers sur le disque local, dans {@code novacore.storage.local-dir} (hors du répertoire servi par
 * l'application). Écriture atomique (fichier temporaire puis renommage).
 */
@Component
class LocalMediaStorage implements MediaStorage {

	/** Seules les clés produites par {@link #newKey} sont acceptées : aucune traversée de répertoire possible. */
	private static final Pattern KEY = Pattern.compile("[a-z]{1,20}/[0-9a-f]{32}\\.(png|jpg)");

	private static final Map<String, String> CONTENT_TYPES = Map.of("png", "image/png", "jpg", "image/jpeg");

	private final Path root;

	LocalMediaStorage(StorageProperties properties) {
		this.root = Path.of(properties.localDir()).toAbsolutePath().normalize();
	}

	@Override
	public String newKey(String folder, String extension) {
		String key = folder + "/" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
		check(key);
		return key;
	}

	@Override
	public void put(String key, byte[] content) {
		Path target = resolve(key);
		try {
			Files.createDirectories(target.getParent());
			Path temp = Files.createTempFile(target.getParent(), "upload-", ".tmp");
			Files.write(temp, content);
			Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Écriture impossible : " + key, ex);
		}
	}

	@Override
	public Optional<StoredFile> get(String key) {
		Path file = resolve(key);
		if (!Files.isRegularFile(file)) {
			return Optional.empty();
		}
		try {
			return Optional.of(new StoredFile(Files.readAllBytes(file), CONTENT_TYPES.get(extension(key))));
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Lecture impossible : " + key, ex);
		}
	}

	@Override
	public void delete(String key) {
		try {
			Files.deleteIfExists(resolve(key));
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Suppression impossible : " + key, ex);
		}
	}

	private Path resolve(String key) {
		check(key);
		Path path = root.resolve(key).normalize();
		if (!path.startsWith(root)) {
			throw new IllegalArgumentException("Clé de stockage invalide");
		}
		return path;
	}

	private static void check(String key) {
		if (key == null || !KEY.matcher(key).matches()) {
			throw new IllegalArgumentException("Clé de stockage invalide");
		}
	}

	private static String extension(String key) {
		return key.substring(key.lastIndexOf('.') + 1);
	}

}
