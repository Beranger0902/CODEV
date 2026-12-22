package com.novacore.feed.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.feed.application.FeedInputs.PostInput;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.Post.LinkPreview;
import com.novacore.feed.domain.PostCategory;
import com.novacore.feed.domain.PostImage;
import com.novacore.feed.domain.PostImageRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.PostStatus;
import com.novacore.feed.domain.PostVisibility;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.project.Projects;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.storage.MediaStorage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Publications : brouillons, publication, modification, suppression, partage interne et épinglage. */
@Service
@Transactional
public class PostService {

	private final PostRepository posts;

	private final PostImageRepository images;

	private final FeedAssembler assembler;

	private final LinkPreviewer previewer;

	private final Catalog catalog;

	private final Projects projects;

	private final Accounts accounts;

	private final MediaStorage storage;

	private final FeedProperties properties;

	private final Clock clock;

	PostService(PostRepository posts, PostImageRepository images, FeedAssembler assembler, LinkPreviewer previewer,
			Catalog catalog, Projects projects, Accounts accounts, MediaStorage storage, FeedProperties properties,
			Clock clock) {
		this.posts = posts;
		this.images = images;
		this.assembler = assembler;
		this.previewer = previewer;
		this.catalog = catalog;
		this.projects = projects;
		this.accounts = accounts;
		this.storage = storage;
		this.properties = properties;
		this.clock = clock;
	}

	public PostView create(Viewer author, PostInput input) {
		Instant now = clock.instant();
		requireQuota(author.id(), now);
		Post draft = Post.draft(author.id(), now);
		List<PostImage> attached = applyContent(draft, author, input, now);
		// Identifiant attribué d'avance : Spring Data fusionne (merge) et renvoie l'instance suivie.
		Post post = posts.saveAndFlush(draft);
		attach(post, attached);
		if (input.publish()) {
			post.publish(now);
		}
		return view(post, author);
	}

	@Transactional(readOnly = true)
	public PostView get(UUID postId, Viewer viewer) {
		return view(loadVisible(postId, viewer), viewer);
	}

	public PostView update(UUID postId, Viewer author, PostInput input) {
		Post post = loadOwn(postId, author);
		Instant now = clock.instant();
		List<PostImage> attached = applyContent(post, author, input, now);
		attach(post, attached);
		if (input.publish()) {
			post.publish(now);
		}
		return view(post, author);
	}

	public PostView publish(UUID postId, Viewer author) {
		Post post = loadOwn(postId, author);
		post.publish(clock.instant());
		return view(post, author);
	}

	/** Suppression par l'auteur : commentaires, réactions, favoris et images partent avec la publication. */
	public void delete(UUID postId, Viewer author) {
		Post post = loadOwn(postId, author);
		List<String> keys = images.findByPostIdOrderByPositionAsc(postId)
			.stream()
			.map(PostImage::getStorageKey)
			.toList();
		if (post.getSharedPostId() != null) {
			posts.addShares(post.getSharedPostId(), -1);
		}
		posts.delete(post);
		deleteFilesAfterCommit(keys);
	}

	/**
	 * Partage interne. On partage toujours l'original (pas un partage de partage), et un partage n'est
	 * jamais plus visible que l'original.
	 */
	public PostView share(UUID postId, Viewer author, String comment) {
		Instant now = clock.instant();
		requireQuota(author.id(), now);
		Post target = loadVisible(postId, author);
		if (target.isShare()) {
			if (target.getSharedPostId() == null) {
				throw ApiException.conflict("SHARE_UNAVAILABLE", "La publication d'origine n'existe plus.");
			}
			target = loadVisible(target.getSharedPostId(), author);
		}
		if (!target.isPublished()) {
			throw ApiException.conflict("POST_NOT_PUBLISHED", "Un brouillon ne peut pas être partagé.");
		}
		PostVisibility visibility = target.getVisibility() == PostVisibility.PUBLIC ? PostVisibility.PUBLIC
				: PostVisibility.MEMBERS_ONLY;
		Post share = Post.share(author.id(), target.getId(),
				FeedRules.text(comment, FeedRules.MAX_BODY, "INVALID_BODY", "Le commentaire"), visibility, now);
		Post saved = posts.saveAndFlush(share);
		posts.addShares(target.getId(), 1);
		return view(saved, author);
	}

	/** Épinglage sur son profil : publications publiées, 3 au plus. */
	public PostView pin(UUID postId, Viewer author) {
		Post post = loadOwn(postId, author);
		if (!post.isPublished() || post.isHiddenByModeration()) {
			throw ApiException.conflict("POST_NOT_PINNABLE", "Seule une publication visible peut être épinglée.");
		}
		if (post.getPinnedAt() == null) {
			if (posts.countByAuthorIdAndPinnedAtIsNotNull(author.id()) >= FeedRules.MAX_PINNED) {
				throw ApiException.conflict("TOO_MANY_PINNED",
						"Pas plus de " + FeedRules.MAX_PINNED + " publications épinglées. Désépinglez-en une.");
			}
			post.pin(clock.instant());
		}
		return view(post, author);
	}

	public PostView unpin(UUID postId, Viewer author) {
		Post post = loadOwn(postId, author);
		post.unpin();
		return view(post, author);
	}

	@Transactional(readOnly = true)
	public Page<PostView> myPosts(Viewer author, String status, Pageable pageable) {
		PostStatus parsed = FeedRules.parse(PostStatus.class, status, PostStatus.PUBLISHED, "INVALID_STATUS");
		return toPage(posts.findByAuthorIdAndStatus(author.id(), parsed, pageable), author);
	}

	/** Publications d'un membre sur son profil, épinglées en tête. */
	@Transactional(readOnly = true)
	public Page<PostView> profilePosts(String username, Viewer viewer, Pageable pageable) {
		AccountSummary account = accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
		return toPage(posts.profilePosts(account.id(), viewer.isAuthenticated(), pageable), viewer);
	}

	// --- partagé avec les autres services du module ---

	Post loadVisible(UUID postId, Viewer viewer) {
		Post post = posts.findById(postId).orElseThrow(PostService::notFound);
		if (!assembler.isVisible(post, viewer)) {
			throw notFound();
		}
		return post;
	}

	/** Publiée, visible et ouverte aux interactions (commentaires, réactions, favoris). */
	Post loadInteractive(UUID postId, Viewer viewer) {
		Post post = loadVisible(postId, viewer);
		if (!post.isPublished() || post.isHiddenByModeration()) {
			throw ApiException.conflict("POST_NOT_PUBLISHED", "Cette publication n'est pas publiée.");
		}
		return post;
	}

	Page<PostView> toPage(Page<Post> page, Viewer viewer) {
		return new PageImpl<>(assembler.toViews(page.getContent(), viewer), page.getPageable(),
				page.getTotalElements());
	}

	static ApiException notFound() {
		return ApiException.notFound("POST_NOT_FOUND", "Publication introuvable.");
	}

	// --- interne ---

	private Post loadOwn(UUID postId, Viewer author) {
		Post post = loadVisible(postId, author);
		if (!post.isAuthor(author.id())) {
			throw ApiException.forbidden("NOT_POST_AUTHOR", "Seul l'auteur peut modifier cette publication.");
		}
		return post;
	}

	/** Valide le contenu, l'applique à la publication et renvoie les images à lui rattacher, dans l'ordre. */
	private List<PostImage> applyContent(Post post, Viewer author, PostInput input, Instant now) {
		String body = FeedRules.text(input.body(), FeedRules.MAX_BODY, "INVALID_BODY", "Le texte");
		PostCategory category = FeedRules.parse(PostCategory.class, input.category(), PostCategory.GENERAL,
				"INVALID_CATEGORY");
		PostVisibility visibility = FeedRules.parse(PostVisibility.class, input.visibility(), PostVisibility.PUBLIC,
				"INVALID_VISIBILITY");
		if (post.isShare()) {
			post.updateContent(body, category, visibility, null, null, null, false, List.of(), now);
			return List.of();
		}
		String link = FeedRules.linkOrNull(input.linkUrl());
		List<UUID> technologyIds = FeedRules.distinct(input.technologyIds(), FeedRules.MAX_TECHNOLOGIES,
				"TOO_MANY_TECHNOLOGIES", "Pas plus de " + FeedRules.MAX_TECHNOLOGIES + " technologies.");
		if (!technologyIds.isEmpty() && catalog.existingTechnologyIds(technologyIds).size() != technologyIds.size()) {
			throw ApiException.badRequest("UNKNOWN_TECHNOLOGY", "Une ou plusieurs technologies sont inconnues.");
		}
		List<PostImage> attached = resolveImages(post, author, input.imageIds());
		UUID projectId = input.projectId();
		if (projectId != null && !projectId.equals(post.getProjectId()) && !projects.isMember(projectId, author.id())) {
			throw ApiException.badRequest("PROJECT_NOT_LINKABLE",
					"Vous ne pouvez présenter qu'un projet CODEV dont vous êtes membre.");
		}
		if (body == null && link == null && attached.isEmpty() && projectId == null) {
			throw ApiException.badRequest("EMPTY_POST", "Ajoutez un texte, un lien, une image ou un projet.");
		}
		LinkPreview preview = Objects.equals(link, post.getLinkUrl()) && link != null
				? new LinkPreview(post.getLinkTitle(), post.getLinkDescription(), post.getLinkSiteName())
				: link == null ? null : previewer.preview(link).orElse(null);
		post.updateContent(body, category, visibility, link, preview, projectId, !attached.isEmpty(), technologyIds,
				now);
		return attached;
	}

	/** Images téléversées par l'auteur, libres ou déjà rattachées à cette publication. */
	private List<PostImage> resolveImages(Post post, Viewer author, List<UUID> requested) {
		List<UUID> ids = FeedRules.distinct(requested, FeedRules.MAX_IMAGES, "TOO_MANY_IMAGES",
				"Pas plus de " + FeedRules.MAX_IMAGES + " images par publication.");
		Map<UUID, PostImage> found = images.findAllById(ids)
			.stream()
			.collect(Collectors.toMap(PostImage::getId, Function.identity()));
		List<PostImage> ordered = new ArrayList<>();
		for (UUID id : ids) {
			PostImage image = found.get(id);
			if (image == null || !image.getUploaderId().equals(author.id())
					|| (image.getPostId() != null && !image.getPostId().equals(post.getId()))) {
				throw ApiException.badRequest("INVALID_IMAGE", "Image inconnue ou déjà utilisée : " + id);
			}
			ordered.add(image);
		}
		return ordered;
	}

	/** Rattache les images dans l'ordre ; celles retirées redeviennent orphelines (purgées plus tard). */
	private void attach(Post post, List<PostImage> attached) {
		if (post.isShare()) {
			return;
		}
		for (PostImage current : images.findByPostIdOrderByPositionAsc(post.getId())) {
			if (!attached.contains(current)) {
				current.detach();
			}
		}
		for (int i = 0; i < attached.size(); i++) {
			attached.get(i).attachTo(post.getId(), i);
		}
	}

	private void requireQuota(UUID authorId, Instant now) {
		if (posts.countByAuthorIdAndCreatedAtAfter(authorId, now.minus(Duration.ofDays(1)))
				>= properties.postsPerDay()) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_POSTS",
					"Vous avez atteint la limite de publications pour aujourd'hui.");
		}
	}

	private PostView view(Post post, Viewer viewer) {
		posts.flush();
		images.flush();
		return assembler.toView(post, viewer).orElseThrow(PostService::notFound);
	}

	private void deleteFilesAfterCommit(List<String> keys) {
		if (keys.isEmpty()) {
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				keys.forEach(storage::delete);
			}
		});
	}

}
