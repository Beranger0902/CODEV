package com.novacore.community.application;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.community.domain.CommunityCommentRepository;
import com.novacore.community.domain.CommunityPostRepository;
import com.novacore.community.domain.CommunityRepository;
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
 * Contenus signalables des communautés : la communauté elle-même (traitée par l'équipe de modération), ses
 * publications et ses commentaires (aussi traités par ses responsables, via le périmètre du dossier).
 */
@Component
@Transactional
class CommunityReportableContent implements ReportableContent {

	private final CommunityRepository communities;

	private final CommunityPostRepository posts;

	private final CommunityCommentRepository comments;

	private final CommunityContentService content;

	private final AuditLogger audit;

	CommunityReportableContent(CommunityRepository communities, CommunityPostRepository posts,
			CommunityCommentRepository comments, CommunityContentService content, AuditLogger audit) {
		this.communities = communities;
		this.posts = posts;
		this.comments = comments;
		this.content = content;
		this.audit = audit;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return EnumSet.of(ReportTargetType.COMMUNITY, ReportTargetType.COMMUNITY_POST,
				ReportTargetType.COMMUNITY_COMMENT);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		return switch (type) {
			// La communauté elle-même relève de l'équipe de modération, pas de ses propres responsables.
			case COMMUNITY -> communities.findById(id).map(c -> new ContentSnapshot(c.getOwnerId(), c.getName(),
					excerpt(c.getDescription()), c.isHiddenByModeration(), !c.isHiddenByModeration(),
					c.isHiddenByModeration()));
			case COMMUNITY_POST -> posts.findById(id).map(p -> new ContentSnapshot(p.getAuthorId(), p.getTitle(),
					excerpt(p.getBody()), p.isHiddenByModeration(), !p.isHiddenByModeration(), p.isHiddenByModeration(),
					p.getCommunityId()));
			case COMMUNITY_COMMENT -> comments.findById(id)
				.flatMap(x -> posts.findById(x.getPostId()).map(p -> new ContentSnapshot(x.getAuthorId(),
						"Commentaire : " + p.getTitle(), excerpt(x.getBody()), false, true, false, p.getCommunityId())));
			default -> Optional.empty();
		};
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		switch (type) {
			case COMMUNITY -> load(communities.findById(id)).hideByModeration();
			case COMMUNITY_POST -> load(posts.findById(id)).hideByModeration();
			case COMMUNITY_COMMENT -> {
				content.removeComment(load(comments.findById(id)));
				audit.record(moderatorId, "COMMUNITY_COMMENT_REMOVED", "COMMUNITY_COMMENT", id, client);
				return RemovalOutcome.DELETED;
			}
			default -> throw new IllegalArgumentException("Type non géré : " + type);
		}
		audit.record(moderatorId, type + "_HIDDEN_BY_MODERATION", type.name(), id, client);
		return RemovalOutcome.HIDDEN;
	}

	@Override
	public void restore(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		if (type == ReportTargetType.COMMUNITY) {
			load(communities.findById(id)).restoreFromModeration();
		}
		else if (type == ReportTargetType.COMMUNITY_POST) {
			load(posts.findById(id)).restoreFromModeration();
		}
		audit.record(moderatorId, type + "_RESTORED_BY_MODERATION", type.name(), id, client);
	}

	private static <T> T load(Optional<T> value) {
		return value.orElseThrow(() -> ApiException.notFound("CONTENT_NOT_FOUND", "Contenu introuvable."));
	}

	private static String excerpt(String text) {
		return text == null || text.length() <= 400 ? text : text.substring(0, 400) + "…";
	}

}
