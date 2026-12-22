package com.novacore.feed.application;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.novacore.feed.domain.BookmarkRepository;
import com.novacore.feed.domain.FollowRepository;
import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostCommentRepository;
import com.novacore.feed.domain.PostImage;
import com.novacore.feed.domain.PostImageRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.ReactionRepository;
import com.novacore.identity.AccountDeleted;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Compte supprimé : ses publications (avec leurs images, commentaires et réactions), ses commentaires,
 * réactions, favoris et abonnements sont effacés ; les compteurs des publications touchées sont recalculés.
 * Les partages de ses publications par d'autres restent, signalés « contenu indisponible ».
 */
@Component
class FeedAccountCleanup {

	private final PostRepository posts;

	private final PostImageRepository images;

	private final PostCommentRepository comments;

	private final ReactionRepository reactions;

	private final BookmarkRepository bookmarks;

	private final FollowRepository follows;

	private final PostImageService imageService;

	FeedAccountCleanup(PostRepository posts, PostImageRepository images, PostCommentRepository comments,
			ReactionRepository reactions, BookmarkRepository bookmarks, FollowRepository follows,
			PostImageService imageService) {
		this.posts = posts;
		this.images = images;
		this.comments = comments;
		this.reactions = reactions;
		this.bookmarks = bookmarks;
		this.follows = follows;
		this.imageService = imageService;
	}

	@ApplicationModuleListener
	void on(AccountDeleted event) {
		UUID userId = event.userId();
		Set<UUID> touched = new HashSet<>(comments.postsCommentedBy(userId));
		touched.addAll(reactions.postsReactedBy(userId));

		List<Post> own = posts.findByAuthorId(userId);
		own.stream().map(Post::getSharedPostId).filter(id -> id != null).forEach(touched::add);
		List<String> keys = images.findByUploaderId(userId).stream().map(PostImage::getStorageKey).toList();

		comments.deleteAllOf(userId);
		reactions.deleteAllOf(userId);
		bookmarks.deleteAllOf(userId);
		follows.deleteAllOf(userId);
		images.deleteAll(images.findByUploaderId(userId));
		posts.deleteAll(own);
		posts.flush();

		own.forEach(p -> touched.remove(p.getId()));
		if (!touched.isEmpty()) {
			posts.recount(touched);
		}
		if (!keys.isEmpty()) {
			imageService.deleteAfterCommit(keys);
		}
	}

}
