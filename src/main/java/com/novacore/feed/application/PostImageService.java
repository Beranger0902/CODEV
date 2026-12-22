package com.novacore.feed.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.novacore.feed.application.FeedViews.ImageUpload;
import com.novacore.feed.domain.PostImage;
import com.novacore.feed.domain.PostImageRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.storage.ImageNormalizer;
import com.novacore.shared.storage.MediaStorage;
import com.novacore.shared.storage.MediaStorage.StoredFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Images des publications : téléversées d'abord (contrôlées et réencodées comme les photos de profil),
 * puis rattachées à une publication. Une image jamais rattachée est purgée au bout de 24 h.
 */
@Service
@Transactional
public class PostImageService {

	/** Plus grand côté conservé pour une image de publication. */
	private static final int MAX_SIDE = 1600;

	private static final Duration ORPHAN_DELAY = Duration.ofHours(24);

	private static final Logger log = LoggerFactory.getLogger(PostImageService.class);

	private final PostImageRepository images;

	private final PostRepository posts;

	private final FeedAssembler assembler;

	private final MediaStorage storage;

	private final FeedProperties properties;

	private final Clock clock;

	PostImageService(PostImageRepository images, PostRepository posts, FeedAssembler assembler, MediaStorage storage,
			FeedProperties properties, Clock clock) {
		this.images = images;
		this.posts = posts;
		this.assembler = assembler;
		this.storage = storage;
		this.properties = properties;
		this.clock = clock;
	}

	public ImageUpload upload(Viewer uploader, byte[] content) {
		Instant now = clock.instant();
		if (images.countByUploaderIdAndCreatedAtAfter(uploader.id(), now.minus(Duration.ofDays(1)))
				>= properties.imagesPerDay()) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_IMAGES",
					"Vous avez atteint la limite d'images pour aujourd'hui.");
		}
		ImageNormalizer.Normalized image = ImageNormalizer.normalize(content, MAX_SIDE);
		String key = storage.newKey("posts", image.extension());
		storage.put(key, image.content());
		deleteOnRollback(key);
		PostImage saved = images.save(new PostImage(uploader.id(), key, image.width(), image.height(), now));
		return new ImageUpload(saved.getId(), FeedAssembler.imageUrl(saved.getId()), saved.getWidth(),
				saved.getHeight());
	}

	/** Une image suit la visibilité de sa publication ; non rattachée, seul son auteur la voit. */
	@Transactional(readOnly = true)
	public StoredFile get(UUID imageId, Viewer viewer) {
		PostImage image = images.findById(imageId).orElseThrow(PostImageService::notFound);
		boolean visible = image.getPostId() == null ? viewer.is(image.getUploaderId())
				: posts.findById(image.getPostId()).map(p -> assembler.isVisible(p, viewer)).orElse(false);
		if (!visible) {
			throw notFound();
		}
		return storage.get(image.getStorageKey()).orElseThrow(PostImageService::notFound);
	}

	/** Purge des images téléversées mais jamais publiées. */
	@Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT1H")
	public void purgeOrphans() {
		List<PostImage> orphans = images.findByPostIdIsNullAndCreatedAtBefore(clock.instant().minus(ORPHAN_DELAY));
		if (orphans.isEmpty()) {
			return;
		}
		List<String> keys = orphans.stream().map(PostImage::getStorageKey).toList();
		images.deleteAll(orphans);
		deleteAfterCommit(keys);
		log.info("{} image(s) orpheline(s) purgée(s)", orphans.size());
	}

	void deleteAfterCommit(List<String> keys) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				keys.forEach(storage::delete);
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
		return ApiException.notFound("IMAGE_NOT_FOUND", "Image introuvable.");
	}

}
