package com.novacore.feed.application;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.feed.domain.Post;
import com.novacore.feed.domain.PostCommentRepository;
import com.novacore.feed.domain.PostRepository;
import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rend publications et commentaires du fil signalables. Une publication retirée est masquée (réversible,
 * son auteur la voit encore) ; un commentaire retiré est supprimé avec ses réponses.
 */
@Component
@Transactional
class FeedReportableContent implements ReportableContent {

	private static final int EXCERPT = 400;

	private final PostRepository posts;

	private final PostCommentRepository comments;

	private final InteractionService interactions;

	private final AuditLogger audit;

	FeedReportableContent(PostRepository posts, PostCommentRepository comments, InteractionService interactions,
			AuditLogger audit) {
		this.posts = posts;
		this.comments = comments;
		this.interactions = interactions;
		this.audit = audit;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return EnumSet.of(ReportTargetType.POST, ReportTargetType.POST_COMMENT);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		if (type == ReportTargetType.POST) {
			return posts.findById(id).filter(Post::isPublished).map(p -> {
				boolean hidden = p.isHiddenByModeration();
				String text = p.getBody() != null ? p.getBody() : p.getLinkUrl();
				return new ContentSnapshot(p.getAuthorId(), title(p), excerpt(text), hidden, !hidden, hidden);
			});
		}
		return comments.findById(id)
			.map(c -> new ContentSnapshot(c.getAuthorId(), "Commentaire d'une publication", excerpt(c.getBody()), false,
					true, false));
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		if (type == ReportTargetType.POST) {
			Post post = posts.findById(id).orElseThrow(PostService::notFound);
			post.hideByModeration();
			audit.record(moderatorId, "POST_HIDDEN_BY_MODERATION", "POST", id, client);
			return RemovalOutcome.HIDDEN;
		}
		interactions.removeComment(comments.findById(id)
			.orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Commentaire introuvable.")));
		audit.record(moderatorId, "POST_COMMENT_DELETED_BY_MODERATION", "POST_COMMENT", id, client);
		return RemovalOutcome.DELETED;
	}

	@Override
	public void restore(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		Post post = posts.findById(id).orElseThrow(PostService::notFound);
		post.restoreFromModeration();
		audit.record(moderatorId, "POST_RESTORED_BY_MODERATION", "POST", id, client);
	}

	private static String title(Post post) {
		if (post.getLinkTitle() != null) {
			return post.getLinkTitle();
		}
		String text = post.getBody() == null ? "Publication" : post.getBody().strip();
		return text.length() <= 80 ? text : text.substring(0, 79) + "…";
	}

	private static String excerpt(String text) {
		return text == null || text.length() <= EXCERPT ? text : text.substring(0, EXCERPT) + "…";
	}

}
