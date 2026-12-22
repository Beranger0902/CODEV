package com.novacore.feed.api;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import com.novacore.feed.application.FeedViews.ImageUpload;
import com.novacore.feed.application.PostImageService;
import com.novacore.shared.storage.MediaStorage.StoredFile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Images des publications : téléversement avant publication, lecture selon la visibilité du post. */
@RestController
@RequestMapping("/api/v1/post-images")
@Tag(name = "Fil d'actualité")
class PostImageController {

	private final PostImageService images;

	PostImageController(PostImageService images) {
		this.images = images;
	}

	@Operation(summary = "Téléverser une image (JPEG ou PNG, 2 Mo) à joindre ensuite à une publication")
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	ImageUpload upload(@AuthenticationPrincipal Jwt jwt, @RequestParam("file") MultipartFile file) throws IOException {
		return images.upload(Viewers.of(jwt), file.getBytes());
	}

	@Operation(summary = "Image d'une publication")
	@GetMapping("/{id}")
	ResponseEntity<byte[]> image(@PathVariable UUID id, @AuthenticationPrincipal @Nullable Jwt jwt) {
		StoredFile file = images.get(id, Viewers.of(jwt));
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(file.contentType()))
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
			.body(file.content());
	}

}
