package com.novacore.profile.application;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.profile.domain.Profile;
import com.novacore.profile.domain.ProfileRepository;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.storage.ImageNormalizer;
import com.novacore.shared.storage.MediaStorage;
import com.novacore.shared.storage.MediaStorage.StoredFile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Photo de profil facultative : téléversement contrôlé, retrait, lecture selon la visibilité du profil. */
@Service
@Transactional
public class AvatarService {

	/** Photo de profil : 512 px au plus. */
	private static final int AVATAR_SIDE = 512;

	private final ProfileRepository profiles;

	private final Accounts accounts;

	private final MediaStorage storage;

	private final Clock clock;

	AvatarService(ProfileRepository profiles, Accounts accounts, MediaStorage storage, Clock clock) {
		this.profiles = profiles;
		this.accounts = accounts;
		this.storage = storage;
		this.clock = clock;
	}

	/** Renvoie l'adresse relative de la nouvelle photo. */
	public String upload(UUID userId, byte[] content) {
		ImageNormalizer.Normalized image = ImageNormalizer.normalize(content, AVATAR_SIDE);
		String key = storage.newKey("avatars", image.extension());
		storage.put(key, image.content());
		Profile profile = profiles.findByUserId(userId).orElseGet(() -> profiles.save(Profile.createFor(userId)));
		String previous = profile.replaceAvatar(key, clock.instant());
		deleteAfterCommit(previous);
		// Si la transaction échoue, le nouveau fichier ne doit pas rester orphelin.
		deleteOnRollback(key);
		AccountSummary account = accounts.findById(userId).orElseThrow();
		return ProfileAssembler.avatarUrl(account.username(), profile);
	}

	public void remove(UUID userId) {
		profiles.findByUserId(userId).ifPresent(profile -> deleteAfterCommit(profile.removeAvatar()));
	}

	/** Photo d'un membre, avec les mêmes règles de visibilité que son profil (404 sinon). */
	@Transactional(readOnly = true)
	public StoredFile get(String username, UUID viewerId) {
		AccountSummary account = accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.orElseThrow(AvatarService::notFound);
		Profile profile = profiles.findByUserId(account.id()).orElseThrow(AvatarService::notFound);
		if (!account.id().equals(viewerId) && !profile.isVisibleTo(viewerId)) {
			throw notFound();
		}
		return Optional.ofNullable(profile.getAvatarKey()).flatMap(storage::get).orElseThrow(AvatarService::notFound);
	}

	/** Compte supprimé : la photo part avec le profil. */
	void deleteFor(Profile profile) {
		deleteAfterCommit(profile.getAvatarKey());
	}

	private void deleteAfterCommit(String key) {
		if (key == null) {
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				storage.delete(key);
			}
		});
	}

	private void deleteOnRollback(String key) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status == STATUS_ROLLED_BACK) {
					storage.delete(key);
				}
			}
		});
	}

	private static ApiException notFound() {
		return ApiException.notFound("AVATAR_NOT_FOUND", "Photo introuvable.");
	}

}
