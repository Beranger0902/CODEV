package com.novacore.feed.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.novacore.feed.application.FeedViews.AuthorView;
import com.novacore.feed.application.FeedViews.CommentView;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.application.FeedViews.ReactionSummary;
import com.novacore.feed.domain.Bookmark;
import com.novacore.feed.domain.BookmarkRepository;
import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostComment;
import com.novacore.feed.domain.PostCommentRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.Reaction;
import com.novacore.feed.domain.ReactionRepository;
import com.novacore.feed.domain.ReactionRepository.TypeCount;
import com.novacore.feed.domain.ReactionType;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Réactions, favoris et commentaires sur les publications. */
@Service
@Transactional
public class InteractionService {

	private final PostService postService;

	private final PostRepository posts;

	private final ReactionRepository reactions;

	private final BookmarkRepository bookmarks;

	private final PostCommentRepository comments;

	private final Accounts accounts;

	private final FeedProperties properties;

	private final Notifier notifier;

	private final Clock clock;

	InteractionService(PostService postService, PostRepository posts, ReactionRepository reactions,
			BookmarkRepository bookmarks, PostCommentRepository comments, Accounts accounts, FeedProperties properties,
			Notifier notifier, Clock clock) {
		this.postService = postService;
		this.posts = posts;
		this.reactions = reactions;
		this.bookmarks = bookmarks;
		this.comments = comments;
		this.accounts = accounts;
		this.properties = properties;
		this.notifier = notifier;
		this.clock = clock;
	}

	// --- réactions ---

	/** Une réaction par membre : réagir à nouveau change son type sans la compter deux fois. */
	public ReactionSummary react(UUID postId, Viewer viewer, String type) {
		Post post = postService.loadInteractive(postId, viewer);
		ReactionType parsed = FeedRules.parse(ReactionType.class, type, ReactionType.LIKE, "INVALID_REACTION");
		Optional<Reaction> existing = reactions.findById(new Reaction.Key(postId, viewer.id()));
		if (existing.isPresent()) {
			existing.get().change(parsed, clock.instant());
		}
		else {
			reactions.save(new Reaction(postId, viewer.id(), parsed, clock.instant()));
			posts.addReactions(post.getId(), 1);
		}
		return summary(postId, viewer);
	}

	public ReactionSummary unreact(UUID postId, Viewer viewer) {
		postService.loadVisible(postId, viewer);
		reactions.findById(new Reaction.Key(postId, viewer.id())).ifPresent(reaction -> {
			reactions.delete(reaction);
			posts.addReactions(postId, -1);
		});
		return summary(postId, viewer);
	}

	private ReactionSummary summary(UUID postId, Viewer viewer) {
		reactions.flush();
		Map<String, Long> byType = new LinkedHashMap<>();
		for (ReactionType t : ReactionType.values()) {
			byType.put(t.name(), 0L);
		}
		for (TypeCount count : reactions.countByType(List.of(postId))) {
			byType.put(count.getType().name(), count.getTotal());
		}
		String mine = reactions.findById(new Reaction.Key(postId, viewer.id())).map(r -> r.getType().name()).orElse(null);
		return new ReactionSummary(postId, posts.countersOf(postId).getReactions(), byType, mine);
	}

	// --- favoris ---

	public void bookmark(UUID postId, Viewer viewer) {
		postService.loadInteractive(postId, viewer);
		Bookmark.Key key = new Bookmark.Key(viewer.id(), postId);
		if (!bookmarks.existsById(key)) {
			bookmarks.save(new Bookmark(viewer.id(), postId, clock.instant()));
		}
	}

	public void unbookmark(UUID postId, Viewer viewer) {
		bookmarks.deleteById(new Bookmark.Key(viewer.id(), postId));
	}

	/** Mes favoris, du plus récent au plus ancien ; une publication devenue invisible n'y apparaît plus. */
	@Transactional(readOnly = true)
	public Page<PostView> bookmarks(Viewer viewer, Pageable pageable) {
		Page<Bookmark> page = bookmarks.ofUser(viewer.id(), pageable);
		List<UUID> ids = page.getContent().stream().map(b -> b.getId().postId()).toList();
		Map<UUID, Post> byId = new HashMap<>();
		posts.findAllById(ids).forEach(p -> byId.put(p.getId(), p));
		List<Post> ordered = ids.stream().map(byId::get).filter(p -> p != null).toList();
		return postService.toPage(new PageImpl<>(ordered, pageable, page.getTotalElements()), viewer);
	}

	// --- commentaires ---

	@Transactional(readOnly = true)
	public Page<CommentView> comments(UUID postId, Viewer viewer, Pageable pageable) {
		Post post = postService.loadVisible(postId, viewer);
		Map<UUID, AuthorView> authors = new HashMap<>();
		return comments.findByPostIdOrderByCreatedAtAsc(postId, pageable).map(c -> view(c, post, viewer, authors));
	}

	/** Commentaire, ou réponse à un commentaire de premier niveau ({@code parentId}). */
	public CommentView comment(UUID postId, Viewer viewer, String body, UUID parentId) {
		Post post = postService.loadInteractive(postId, viewer);
		Instant now = clock.instant();
		if (comments.countByAuthorIdAndCreatedAtAfter(viewer.id(), now.minus(Duration.ofDays(1)))
				>= properties.commentsPerDay()) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_COMMENTS",
					"Vous avez atteint la limite de commentaires pour aujourd'hui.");
		}
		String text = requireBody(body);
		PostComment parent = null;
		if (parentId != null) {
			parent = comments.findById(parentId)
				.filter(c -> c.getPostId().equals(postId))
				.orElseThrow(() -> ApiException.badRequest("INVALID_PARENT", "Commentaire parent introuvable."));
			if (parent.getParentId() != null) {
				throw ApiException.badRequest("INVALID_PARENT", "On répond à un commentaire, pas à une réponse.");
			}
		}
		PostComment comment = comments.save(new PostComment(postId, viewer.id(), parentId, text, now));
		posts.addComments(postId, 1);
		String link = "/posts/" + postId;
		notifier.notify(new Notice(post.getAuthorId(), viewer.id(), "POST_COMMENT",
				"Nouveau commentaire sur votre publication", excerpt(text), link));
		if (parent != null && !parent.getAuthorId().equals(post.getAuthorId())) {
			notifier.notify(new Notice(parent.getAuthorId(), viewer.id(), "COMMENT_REPLY",
					"Réponse à votre commentaire", excerpt(text), link));
		}
		return view(comment, post, viewer, new HashMap<>());
	}

	public CommentView editComment(UUID commentId, Viewer viewer, String body) {
		PostComment comment = loadComment(commentId);
		if (!viewer.is(comment.getAuthorId())) {
			throw ApiException.forbidden("NOT_COMMENT_AUTHOR", "Seul l'auteur peut modifier ce commentaire.");
		}
		Post post = postService.loadInteractive(comment.getPostId(), viewer);
		comment.edit(requireBody(body), clock.instant());
		return view(comment, post, viewer, new HashMap<>());
	}

	/** L'auteur du commentaire, celui de la publication ou un modérateur ; les réponses partent avec. */
	public void deleteComment(UUID commentId, Viewer viewer) {
		PostComment comment = loadComment(commentId);
		Post post = posts.findById(comment.getPostId()).orElseThrow(PostService::notFound);
		if (!viewer.is(comment.getAuthorId()) && !viewer.is(post.getAuthorId()) && !viewer.moderator()) {
			throw ApiException.forbidden("NOT_ALLOWED_TO_DELETE",
					"Seuls l'auteur, celui de la publication et les modérateurs peuvent supprimer ce commentaire.");
		}
		removeComment(comment);
	}

	/** Suppression sans contrôle de droits (modération) : retire aussi les réponses et ajuste le compteur. */
	void removeComment(PostComment comment) {
		long replies = comment.getParentId() == null ? comments.countByParentId(comment.getId()) : 0;
		comments.delete(comment);
		posts.addComments(comment.getPostId(), (int) -(1 + replies));
	}

	private PostComment loadComment(UUID commentId) {
		return comments.findById(commentId)
			.orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Commentaire introuvable."));
	}

	private CommentView view(PostComment c, Post post, Viewer viewer, Map<UUID, AuthorView> authors) {
		AuthorView author = authors.computeIfAbsent(c.getAuthorId(), id -> accounts.findById(id)
			.filter(AccountSummary::active)
			.map(a -> new AuthorView(a.id(), a.username(), a.displayName()))
			.orElse(new AuthorView(id, null, "Compte indisponible")));
		boolean own = viewer.is(c.getAuthorId());
		return new CommentView(c.getId(), c.getPostId(), c.getParentId(), author, c.getBody(), c.getCreatedAt(),
				c.getEditedAt(), own, own || viewer.is(post.getAuthorId()) || viewer.moderator());
	}

	private static String excerpt(String text) {
		return text.length() <= 120 ? text : text.substring(0, 119) + "…";
	}

	private static String requireBody(String body) {
		String text = FeedRules.text(body, FeedRules.MAX_COMMENT, "INVALID_COMMENT", "Le commentaire");
		if (text == null) {
			throw ApiException.badRequest("INVALID_COMMENT", "Le commentaire est vide.");
		}
		return text;
	}

}
