package com.novacore.feed.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.catalog.Catalog;
import com.novacore.catalog.TechnologyView;
import com.novacore.feed.application.FeedViews.AuthorView;
import com.novacore.feed.application.FeedViews.ImageView;
import com.novacore.feed.application.FeedViews.LinkView;
import com.novacore.feed.application.FeedViews.PostView;
import com.novacore.feed.application.FeedViews.ProjectView;
import com.novacore.feed.domain.BookmarkRepository;
import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostImage;
import com.novacore.feed.domain.PostImageRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.feed.domain.PostVisibility;
import com.novacore.feed.domain.Reaction;
import com.novacore.feed.domain.ReactionRepository;
import com.novacore.feed.domain.ReactionRepository.TypeCount;
import com.novacore.feed.domain.ReactionType;
import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.project.ProjectCard;
import com.novacore.project.Projects;
import org.springframework.stereotype.Component;

/**
 * Construit les vues des publications pour un lecteur, en lot (une requête par nature d'information pour
 * toute la page), et retire ce qu'il n'a pas le droit de voir.
 */
@Component
class FeedAssembler {

	private final PostRepository posts;

	private final PostImageRepository images;

	private final ReactionRepository reactions;

	private final BookmarkRepository bookmarks;

	private final Accounts accounts;

	private final Catalog catalog;

	private final Projects projects;

	FeedAssembler(PostRepository posts, PostImageRepository images, ReactionRepository reactions,
			BookmarkRepository bookmarks, Accounts accounts, Catalog catalog, Projects projects) {
		this.posts = posts;
		this.images = images;
		this.reactions = reactions;
		this.bookmarks = bookmarks;
		this.accounts = accounts;
		this.catalog = catalog;
		this.projects = projects;
	}

	/**
	 * L'auteur voit toujours ses publications (brouillons et masquées comprises). Les autres : publiée,
	 * non masquée, auteur actif, et réservée aux membres seulement si le lecteur est connecté.
	 */
	static boolean canView(Post post, Viewer viewer, boolean authorActive) {
		if (viewer.is(post.getAuthorId())) {
			return true;
		}
		return authorActive && post.isPublished() && !post.isHiddenByModeration()
				&& (post.getVisibility() == PostVisibility.PUBLIC || viewer.isAuthenticated());
	}

	Optional<PostView> toView(Post post, Viewer viewer) {
		return toViews(List.of(post), viewer).stream().findFirst();
	}

	boolean isVisible(Post post, Viewer viewer) {
		return canView(post, viewer, new People().active(post.getAuthorId()));
	}

	List<PostView> toViews(List<Post> page, Viewer viewer) {
		People people = new People();
		List<Post> visible = page.stream().filter(p -> canView(p, viewer, people.active(p.getAuthorId()))).toList();
		if (visible.isEmpty()) {
			return List.of();
		}
		Set<UUID> sharedIds = visible.stream()
			.map(Post::getSharedPostId)
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		Map<UUID, Post> shared = posts.findAllById(sharedIds)
			.stream()
			.filter(p -> canView(p, viewer, people.active(p.getAuthorId())))
			.collect(Collectors.toMap(Post::getId, Function.identity()));

		List<Post> all = new ArrayList<>(visible);
		all.addAll(shared.values());
		Context ctx = new Context(all, viewer, people);
		return visible.stream()
			.map(p -> view(p, viewer, ctx, p.getSharedPostId() == null ? null : shared.get(p.getSharedPostId())))
			.toList();
	}

	private PostView view(Post p, Viewer viewer, Context ctx, Post original) {
		PostView sharedView = original == null ? null : view(original, viewer, ctx, null);
		boolean own = viewer.is(p.getAuthorId());
		LinkView link = p.getLinkUrl() == null ? null
				: new LinkView(p.getLinkUrl(), p.getLinkTitle(), p.getLinkDescription(), p.getLinkSiteName());
		ProjectView project = p.getProjectId() == null ? null : ctx.project(p.getProjectId());
		return new PostView(p.getId(), "/posts/" + p.getId(), p.getType().name(), p.getCategory().name(),
				p.getVisibility().name(), p.getStatus().name(), ctx.people.author(p.getAuthorId()), p.getBody(), link,
				ctx.images.getOrDefault(p.getId(), List.of()), ctx.technologies(p.getTechnologyIds()), project,
				sharedView, p.isShare() && original == null, p.getReactionCount(),
				ctx.reactionCounts.getOrDefault(p.getId(), new EnumMapView()), ctx.viewerReactions.get(p.getId()),
				p.getCommentCount(), p.getShareCount(), ctx.bookmarked.contains(p.getId()), p.getPinnedAt() != null,
				own && p.isHiddenByModeration(), p.getCreatedAt(), p.getPublishedAt(), p.getEditedAt(), own);
	}

	static String imageUrl(UUID imageId) {
		return "/api/v1/post-images/" + imageId;
	}

	/** Données d'une page, chargées en lot. */
	private final class Context {

		final People people;

		final Map<UUID, List<ImageView>> images = new HashMap<>();

		final Map<UUID, Map<String, Long>> reactionCounts = new HashMap<>();

		final Map<UUID, String> viewerReactions = new HashMap<>();

		final Set<UUID> bookmarked = new HashSet<>();

		final Map<UUID, TechnologyView> technologies;

		final Map<UUID, Optional<ProjectView>> projectCache = new HashMap<>();

		final Viewer viewer;

		Context(List<Post> page, Viewer viewer, People people) {
			this.people = people;
			this.viewer = viewer;
			Set<UUID> ids = page.stream().map(Post::getId).collect(Collectors.toCollection(LinkedHashSet::new));
			for (PostImage image : FeedAssembler.this.images.findByPostIdInOrderByPositionAsc(ids)) {
				this.images.computeIfAbsent(image.getPostId(), k -> new ArrayList<>())
					.add(new ImageView(image.getId(), imageUrl(image.getId()), image.getWidth(), image.getHeight()));
			}
			for (TypeCount count : reactions.countByType(ids)) {
				reactionCounts.computeIfAbsent(count.getPostId(), k -> new EnumMapView())
					.put(count.getType().name(), count.getTotal());
			}
			if (viewer.isAuthenticated()) {
				for (Reaction reaction : reactions.ofUser(viewer.id(), ids)) {
					viewerReactions.put(reaction.getId().postId(), reaction.getType().name());
				}
				bookmarked.addAll(bookmarks.bookmarkedAmong(viewer.id(), ids));
			}
			Set<UUID> techIds = page.stream()
				.flatMap(p -> p.getTechnologyIds().stream())
				.collect(Collectors.toSet());
			this.technologies = techIds.isEmpty() ? Map.of()
					: catalog.technologies(techIds)
						.stream()
						.collect(Collectors.toMap(TechnologyView::id, Function.identity()));
		}

		List<TechnologyView> technologies(Collection<UUID> ids) {
			return ids.stream().map(technologies::get).filter(Objects::nonNull).toList();
		}

		/** Un projet que le lecteur ne peut pas voir n'est pas montré (la publication reste). */
		ProjectView project(UUID projectId) {
			return projectCache.computeIfAbsent(projectId, id -> projects.visibleCard(id, viewer.id()).map(
					(ProjectCard c) -> new ProjectView(c.id(), c.name(), c.status(), c.summary(), c.recruiting())))
				.orElse(null);
		}

	}

	/** Répartition ordonnée comme l'énumération des réactions. */
	private static final class EnumMapView extends LinkedHashMap<String, Long> {

		EnumMapView() {
			for (ReactionType type : ReactionType.values()) {
				put(type.name(), 0L);
			}
		}

	}

	/** Comptes affichés, avec un cache le temps d'une requête. */
	final class People {

		private final Map<UUID, Optional<AccountSummary>> cache = new HashMap<>();

		Optional<AccountSummary> get(UUID id) {
			return cache.computeIfAbsent(id, accounts::findById);
		}

		boolean active(UUID id) {
			return get(id).map(AccountSummary::active).orElse(false);
		}

		AuthorView author(UUID id) {
			return get(id).map(a -> new AuthorView(a.id(), a.username(), a.displayName()))
				.orElse(new AuthorView(id, null, "Compte supprimé"));
		}

	}

}
