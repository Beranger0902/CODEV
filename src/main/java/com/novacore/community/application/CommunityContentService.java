package com.novacore.community.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.community.application.CommunityViews.ActivityItem;
import com.novacore.community.application.CommunityViews.CommentView;
import com.novacore.community.application.CommunityViews.PostView;
import com.novacore.community.domain.Community;
import com.novacore.community.domain.CommunityComment;
import com.novacore.community.domain.CommunityCommentRepository;
import com.novacore.community.domain.CommunityMember;
import com.novacore.community.domain.CommunityMemberRepository;
import com.novacore.community.domain.CommunityPost;
import com.novacore.community.domain.CommunityPostRepository;
import com.novacore.community.domain.CommunityRepository;
import com.novacore.community.domain.MemberStatus;
import com.novacore.community.domain.PostKind;
import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Publications, commentaires, annonces épinglées et activité récente d'une communauté. */
@Service
@Transactional
public class CommunityContentService {

	private static final int POSTS_PER_DAY = 30;

	private static final int COMMENTS_PER_DAY = 200;

	private final CommunityRepository communities;

	private final CommunityMemberRepository members;

	private final CommunityPostRepository posts;

	private final CommunityCommentRepository comments;

	private final CommunityAccess access;

	private final Notifier notifier;

	private final Clock clock;

	CommunityContentService(CommunityRepository communities, CommunityMemberRepository members,
			CommunityPostRepository posts, CommunityCommentRepository comments, CommunityAccess access, Notifier notifier,
			Clock clock) {
		this.communities = communities;
		this.members = members;
		this.posts = posts;
		this.comments = comments;
		this.access = access;
		this.notifier = notifier;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public Page<PostView> posts(String slug, UUID viewerId, String kind, Pageable pageable) {
		Community c = access.bySlug(slug, viewerId);
		access.requireRead(c, viewerId);
		PostKind parsed = StringUtils.hasText(kind) ? CommunityRules.parse(PostKind.class, kind, null, "INVALID_KIND")
				: null;
		Optional<CommunityMember> me = access.membership(c, viewerId);
		CommunityAccess.People people = access.people();
		return posts.feed(c.getId(), parsed, pageable).map(p -> view(p, viewerId, me, people));
	}

	/** Les annonces sont réservées aux responsables et prévennent les membres. */
	public PostView publish(String slug, UUID authorId, PostInput input) {
		Community c = access.bySlug(slug, authorId);
		CommunityMember me = access.requireActive(c, authorId);
		PostKind kind = CommunityRules.parse(PostKind.class, input.kind(), PostKind.DISCUSSION, "INVALID_KIND");
		if (kind == PostKind.ANNOUNCEMENT && !me.canManage()) {
			throw ApiException.forbidden("NOT_COMMUNITY_MANAGER", "Seuls les responsables publient des annonces.");
		}
		Instant now = clock.instant();
		if (posts.countByAuthorIdAndCreatedAtAfter(authorId, now.minus(Duration.ofDays(1))) >= POSTS_PER_DAY) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_POSTS",
					"Vous avez atteint la limite de publications pour aujourd'hui.");
		}
		String link = CommunityRules.linkOrNull(input.linkUrl());
		if (kind == PostKind.RESOURCE && link == null) {
			throw ApiException.badRequest("LINK_REQUIRED", "Une ressource partage un lien.");
		}
		CommunityPost post = posts.save(new CommunityPost(c.getId(), authorId, kind,
				CommunityRules.requireText(input.title(), 3, 200, "INVALID_TITLE", "Le titre"),
				CommunityRules.optionalText(input.body(), 10000, "INVALID_BODY", "Le texte"), link, now));
		if (kind == PostKind.ANNOUNCEMENT) {
			List<UUID> recipients = members.findByCommunityIdAndStatus(c.getId(), MemberStatus.ACTIVE)
				.stream()
				.map(CommunityMember::getUserId)
				.limit(CommunityRules.ANNOUNCEMENT_RECIPIENTS)
				.toList();
			notifier.notifyAll(recipients, authorId, "COMMUNITY_ANNOUNCEMENT", "Annonce : " + post.getTitle(),
					c.getName(), "/communities/" + c.getSlug() + "/posts/" + post.getId());
		}
		return view(post, authorId, Optional.of(me), access.people());
	}

	public PostView edit(UUID postId, UUID actorId, PostInput input) {
		CommunityPost post = loadPost(postId);
		Community c = community(post);
		if (!post.getAuthorId().equals(actorId)) {
			throw ApiException.forbidden("NOT_POST_AUTHOR", "Seul l'auteur peut modifier cette publication.");
		}
		access.requireActive(c, actorId);
		String link = CommunityRules.linkOrNull(input.linkUrl());
		if (post.getKind() == PostKind.RESOURCE && link == null) {
			throw ApiException.badRequest("LINK_REQUIRED", "Une ressource partage un lien.");
		}
		post.edit(CommunityRules.requireText(input.title(), 3, 200, "INVALID_TITLE", "Le titre"),
				CommunityRules.optionalText(input.body(), 10000, "INVALID_BODY", "Le texte"), link, clock.instant());
		return view(post, actorId, access.membership(c, actorId), access.people());
	}

	/** Suppression par l'auteur ou un responsable de la communauté. */
	public void delete(UUID postId, UUID actorId) {
		CommunityPost post = loadPost(postId);
		Community c = community(post);
		if (!post.getAuthorId().equals(actorId)) {
			access.requireManager(c, actorId);
		}
		posts.delete(post);
	}

	/** Épinglage par les responsables, 3 publications au plus. */
	public PostView pin(UUID postId, UUID actorId, boolean pinned) {
		CommunityPost post = loadPost(postId);
		Community c = community(post);
		CommunityMember me = access.requireManager(c, actorId);
		if (pinned && post.getPinnedAt() == null) {
			if (posts.countByCommunityIdAndPinnedAtIsNotNull(c.getId()) >= CommunityRules.MAX_PINNED) {
				throw ApiException.conflict("TOO_MANY_PINNED",
						"Pas plus de " + CommunityRules.MAX_PINNED + " publications épinglées.");
			}
			post.pin(clock.instant());
		}
		else if (!pinned) {
			post.unpin();
		}
		return view(post, actorId, Optional.of(me), access.people());
	}

	@Transactional(readOnly = true)
	public Page<CommentView> comments(UUID postId, UUID viewerId, Pageable pageable) {
		CommunityPost post = loadPost(postId);
		Community c = community(post);
		access.requireRead(c, viewerId);
		Optional<CommunityMember> me = access.membership(c, viewerId);
		CommunityAccess.People people = access.people();
		return comments.findByPostIdOrderByCreatedAtAsc(postId, pageable).map(x -> commentView(x, viewerId, me, people));
	}

	public CommentView comment(UUID postId, UUID authorId, String body) {
		CommunityPost post = loadPost(postId);
		Community c = community(post);
		CommunityMember me = access.requireActive(c, authorId);
		Instant now = clock.instant();
		if (comments.countByAuthorIdAndCreatedAtAfter(authorId, now.minus(Duration.ofDays(1))) >= COMMENTS_PER_DAY) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_COMMENTS",
					"Vous avez atteint la limite de commentaires pour aujourd'hui.");
		}
		CommunityComment comment = comments.save(new CommunityComment(postId, authorId,
				CommunityRules.requireText(body, 1, 2000, "INVALID_COMMENT", "Le commentaire"), now));
		posts.addComments(postId, 1);
		notifier.notify(new Notice(post.getAuthorId(), authorId, "COMMUNITY_COMMENT", "Nouveau commentaire",
				post.getTitle() + " — " + c.getName(), "/communities/" + c.getSlug() + "/posts/" + postId));
		return commentView(comment, authorId, Optional.of(me), access.people());
	}

	public CommentView editComment(UUID commentId, UUID actorId, String body) {
		CommunityComment comment = loadComment(commentId);
		if (!comment.getAuthorId().equals(actorId)) {
			throw ApiException.forbidden("NOT_COMMENT_AUTHOR", "Seul l'auteur peut modifier ce commentaire.");
		}
		Community c = community(loadPost(comment.getPostId()));
		access.requireActive(c, actorId);
		comment.edit(CommunityRules.requireText(body, 1, 2000, "INVALID_COMMENT", "Le commentaire"), clock.instant());
		return commentView(comment, actorId, access.membership(c, actorId), access.people());
	}

	public void deleteComment(UUID commentId, UUID actorId) {
		CommunityComment comment = loadComment(commentId);
		Community c = community(loadPost(comment.getPostId()));
		if (!comment.getAuthorId().equals(actorId)) {
			access.requireManager(c, actorId);
		}
		removeComment(comment);
	}

	void removeComment(CommunityComment comment) {
		comments.delete(comment);
		posts.addComments(comment.getPostId(), -1);
	}

	/** Activité récente : dernières adhésions, publications et commentaires, du plus récent au plus ancien. */
	@Transactional(readOnly = true)
	public List<ActivityItem> activity(String slug, UUID viewerId) {
		Community c = access.bySlug(slug, viewerId);
		access.requireRead(c, viewerId);
		CommunityAccess.People people = access.people();
		List<ActivityItem> items = new ArrayList<>();
		members.findTop10ByCommunityIdAndStatusOrderByJoinedAtDesc(c.getId(), MemberStatus.ACTIVE)
			.forEach(m -> items.add(new ActivityItem("JOINED", m.getJoinedAt(), people.get(m.getUserId()), null, null)));
		List<CommunityPost> recent = posts.findTop10ByCommunityIdAndHiddenByModerationFalseOrderByCreatedAtDesc(c.getId());
		recent.forEach(p -> items.add(new ActivityItem("POSTED", p.getCreatedAt(), people.get(p.getAuthorId()),
				p.getId(), p.getTitle())));
		List<UUID> ids = posts.idsOf(c.getId());
		if (!ids.isEmpty()) {
			List<CommunityComment> latest = comments.findTop10ByPostIdInOrderByCreatedAtDesc(ids);
			Map<UUID, CommunityPost> byId = posts
				.findAllById(latest.stream().map(CommunityComment::getPostId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(CommunityPost::getId, Function.identity()));
			latest.stream()
				.filter(x -> byId.containsKey(x.getPostId()) && !byId.get(x.getPostId()).isHiddenByModeration())
				.forEach(x -> items.add(new ActivityItem("COMMENTED", x.getCreatedAt(), people.get(x.getAuthorId()),
						x.getPostId(), byId.get(x.getPostId()).getTitle())));
		}
		return items.stream().sorted(Comparator.comparing(ActivityItem::at).reversed()).limit(20).toList();
	}

	// --- interne ---

	private CommunityPost loadPost(UUID postId) {
		return posts.findById(postId)
			.filter(p -> !p.isHiddenByModeration())
			.orElseThrow(() -> ApiException.notFound("POST_NOT_FOUND", "Publication introuvable."));
	}

	private CommunityComment loadComment(UUID commentId) {
		return comments.findById(commentId)
			.orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Commentaire introuvable."));
	}

	private Community community(CommunityPost post) {
		return communities.findById(post.getCommunityId())
			.filter(c -> !c.isHiddenByModeration())
			.orElseThrow(CommunityAccess::notFound);
	}

	private PostView view(CommunityPost p, UUID viewerId, Optional<CommunityMember> me,
			CommunityAccess.People people) {
		boolean own = p.getAuthorId().equals(viewerId);
		boolean manager = me.map(CommunityMember::canManage).orElse(false);
		return new PostView(p.getId(), p.getCommunityId(), p.getKind().name(), p.getTitle(), p.getBody(), p.getLinkUrl(),
				people.get(p.getAuthorId()), p.getPinnedAt() != null, p.getCommentCount(), p.getCreatedAt(),
				p.getEditedAt(), own, own || manager, manager);
	}

	private CommentView commentView(CommunityComment x, UUID viewerId, Optional<CommunityMember> me,
			CommunityAccess.People people) {
		boolean own = x.getAuthorId().equals(viewerId);
		return new CommentView(x.getId(), x.getPostId(), people.get(x.getAuthorId()), x.getBody(), x.getCreatedAt(),
				x.getEditedAt(), own, own || me.map(CommunityMember::canManage).orElse(false));
	}

	public record PostInput(String kind, String title, String body, String linkUrl) {
	}

}
