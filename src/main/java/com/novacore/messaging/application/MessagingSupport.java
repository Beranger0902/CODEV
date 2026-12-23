package com.novacore.messaging.application;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.identity.AccountDeleted;
import com.novacore.messaging.domain.MessageRepository;
import com.novacore.messaging.domain.UserBlockRepository;
import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signalement d'un message (seul le message signalé est montré aux modérateurs ; le retirer le remplace
 * définitivement par une mention dans la conversation) et nettoyage à la suppression d'un compte (ses
 * messages et blocages sont effacés).
 */
@Component
@Transactional
class MessagingSupport implements ReportableContent {

	private final MessageRepository messages;

	private final UserBlockRepository blocks;

	private final AuditLogger audit;

	MessagingSupport(MessageRepository messages, UserBlockRepository blocks, AuditLogger audit) {
		this.messages = messages;
		this.blocks = blocks;
		this.audit = audit;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return Set.of(ReportTargetType.MESSAGE);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		return messages.findById(id)
			.map(m -> new ContentSnapshot(m.getSenderId(), "Message privé",
					m.getBody().length() <= 400 ? m.getBody() : m.getBody().substring(0, 400) + "…",
					m.isRemovedByModeration(), !m.isRemovedByModeration(), false));
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		messages.findById(id)
			.orElseThrow(() -> ApiException.notFound("MESSAGE_NOT_FOUND", "Message introuvable."))
			.removeByModeration();
		audit.record(moderatorId, "MESSAGE_REMOVED_BY_MODERATION", "MESSAGE", id, client);
		return RemovalOutcome.DELETED;
	}

	@ApplicationModuleListener
	void on(AccountDeleted event) {
		messages.deleteAllOf(event.userId());
		blocks.deleteAllOf(event.userId());
	}

}
