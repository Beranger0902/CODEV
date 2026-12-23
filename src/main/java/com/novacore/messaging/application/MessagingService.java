package com.novacore.messaging.application;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.messaging.domain.Conversation;
import com.novacore.messaging.domain.ConversationRepository;
import com.novacore.messaging.domain.Message;
import com.novacore.messaging.domain.MessageRepository;
import com.novacore.messaging.domain.UserBlock;
import com.novacore.messaging.domain.UserBlockRepository;
import com.novacore.project.ProjectCard;
import com.novacore.project.Projects;
import com.novacore.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Messagerie privée entre membres (catalogue §9) : conversations, historique, non-lus, archivage, blocage.
 * Garde-fous contre les messages indésirables : blocage dans les deux sens, plafond de messages et de
 * premiers contacts par jour, comptes inactifs injoignables.
 */
@Service
@Transactional
public class MessagingService {

	static final int MAX_BODY = 4000;

	private final ConversationRepository conversations;

	private final MessageRepository messages;

	private final UserBlockRepository blocks;

	private final Accounts accounts;

	private final Projects projects;

	private final MessagingLimits limits;

	private final Clock clock;

	MessagingService(ConversationRepository conversations, MessageRepository messages, UserBlockRepository blocks,
			Accounts accounts, Projects projects, MessagingLimits limits, Clock clock) {
		this.conversations = conversations;
		this.messages = messages;
		this.blocks = blocks;
		this.accounts = accounts;
		this.projects = projects;
		this.limits = limits;
		this.clock = clock;
	}

	/** Écrit à un membre : la conversation est créée au premier message. */
	public MessageView sendTo(UUID senderId, String recipientUsername, MessageInput input) {
		AccountSummary recipient = activeMember(recipientUsername);
		if (recipient.id().equals(senderId)) {
			throw ApiException.badRequest("CANNOT_MESSAGE_SELF", "Vous ne pouvez pas vous écrire à vous-même.");
		}
		UUID[] pair = Conversation.orderedPair(senderId, recipient.id());
		Instant now = clock.instant();
		Conversation conversation = conversations.findByParticipantAAndParticipantB(pair[0], pair[1]).orElseGet(() -> {
			if (conversations.countByStartedByAndCreatedAtAfter(senderId, now.minus(Duration.ofDays(1)))
					>= limits.newConversationsPerDay()) {
				throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_CONVERSATIONS",
						"Vous avez contacté beaucoup de nouveaux membres aujourd'hui. Réessayez demain.");
			}
			return conversations.saveAndFlush(Conversation.between(senderId, recipient.id(), now));
		});
		return send(conversation, senderId, input, now);
	}

	public MessageView reply(UUID conversationId, UUID senderId, MessageInput input) {
		return send(load(conversationId, senderId), senderId, input, clock.instant());
	}

	@Transactional(readOnly = true)
	public Page<ConversationView> conversations(UUID userId, boolean archived, Pageable pageable) {
		Page<Conversation> page = conversations.ofUser(userId, archived, pageable);
		List<UUID> ids = page.getContent().stream().map(Conversation::getId).toList();
		Map<UUID, Message> last = ids.isEmpty() ? Map.of()
				: messages.lastOf(ids).stream().collect(Collectors.toMap(Message::getConversationId, Function.identity()));
		People people = new People();
		return page.map(c -> new ConversationView(c.getId(), people.get(c.otherThan(userId)),
				Optional.ofNullable(last.get(c.getId())).map(m -> preview(m)).orElse(null), c.getLastMessageAt(),
				unread(c, userId), c.isArchivedFor(userId), blocks.blockedEitherWay(userId, c.otherThan(userId))));
	}

	/** Historique par tranches : {@code before} est la date du plus ancien message déjà reçu. */
	@Transactional(readOnly = true)
	public List<MessageView> history(UUID conversationId, UUID userId, Instant before, int size) {
		Conversation conversation = load(conversationId, userId);
		Instant cursor = before != null ? before : clock.instant().plusSeconds(1);
		People people = new People();
		return messages.history(conversation.getId(), cursor, PageRequest.of(0, Math.min(Math.max(size, 1), 100)))
			.stream()
			.map(m -> view(m, userId, people))
			.toList();
	}

	public ConversationState markRead(UUID conversationId, UUID userId) {
		Conversation conversation = load(conversationId, userId);
		conversation.markRead(userId, clock.instant());
		return new ConversationState(conversationId, 0, conversation.isArchivedFor(userId));
	}

	public ConversationState archive(UUID conversationId, UUID userId, boolean archived) {
		Conversation conversation = load(conversationId, userId);
		conversation.archive(userId, archived);
		return new ConversationState(conversationId, unread(conversation, userId), archived);
	}

	@Transactional(readOnly = true)
	public long unreadTotal(UUID userId) {
		return conversations.unreadTotal(userId);
	}

	// --- blocage ---

	public void block(UUID userId, String username) {
		AccountSummary target = accounts.findByUsername(username)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
		if (target.id().equals(userId)) {
			throw ApiException.badRequest("CANNOT_BLOCK_SELF", "Vous ne pouvez pas vous bloquer vous-même.");
		}
		UserBlock.Key key = new UserBlock.Key(userId, target.id());
		if (!blocks.existsById(key)) {
			blocks.save(new UserBlock(userId, target.id(), clock.instant()));
		}
	}

	public void unblock(UUID userId, String username) {
		accounts.findByUsername(username).ifPresent(t -> blocks.deleteById(new UserBlock.Key(userId, t.id())));
	}

	@Transactional(readOnly = true)
	public List<BlockedView> blocked(UUID userId) {
		People people = new People();
		return blocks.blockedBy(userId)
			.stream()
			.map(b -> new BlockedView(people.get(b.getId().blockedId()), b.getCreatedAt()))
			.toList();
	}

	// --- interne ---

	private MessageView send(Conversation conversation, UUID senderId, MessageInput input, Instant now) {
		UUID otherId = conversation.otherThan(senderId);
		if (blocks.blockedEitherWay(senderId, otherId)) {
			throw ApiException.forbidden("BLOCKED", "Vous ne pouvez pas écrire à ce membre.");
		}
		if (!accounts.findById(otherId).map(AccountSummary::active).orElse(false)) {
			throw ApiException.conflict("RECIPIENT_UNAVAILABLE", "Ce membre n'est plus joignable.");
		}
		if (messages.countBySenderIdAndCreatedAtAfter(senderId, now.minus(Duration.ofDays(1)))
				>= limits.messagesPerDay()) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_MESSAGES",
					"Vous avez atteint la limite de messages pour aujourd'hui.");
		}
		String body = StringUtils.hasText(input.body()) ? input.body().strip() : "";
		if (body.isEmpty() || body.length() > MAX_BODY) {
			throw ApiException.badRequest("INVALID_MESSAGE", "Le message doit contenir entre 1 et 4000 caractères.");
		}
		UUID projectId = input.projectId();
		if (projectId != null && projects.visibleCard(projectId, senderId).isEmpty()) {
			throw ApiException.badRequest("UNKNOWN_PROJECT", "Projet introuvable.");
		}
		Message message = messages.save(new Message(conversation.getId(), senderId, body, linkOrNull(input.linkUrl()),
				projectId, now));
		conversation.messageSent(senderId, now);
		return view(message, senderId, new People());
	}

	private Conversation load(UUID conversationId, UUID userId) {
		// La conversation d'autres membres est traitée comme introuvable.
		return conversations.findById(conversationId)
			.filter(c -> c.involves(userId))
			.orElseThrow(() -> ApiException.notFound("CONVERSATION_NOT_FOUND", "Conversation introuvable."));
	}

	private long unread(Conversation c, UUID userId) {
		Instant since = c.lastReadAt(userId) != null ? c.lastReadAt(userId) : Instant.EPOCH;
		return messages.countByConversationIdAndSenderIdNotAndCreatedAtAfter(c.getId(), userId, since);
	}

	private MessageView view(Message m, UUID viewerId, People people) {
		boolean removed = m.isRemovedByModeration();
		ProjectRef project = removed || m.getProjectId() == null ? null
				: projects.visibleCard(m.getProjectId(), viewerId)
					.map((ProjectCard c) -> new ProjectRef(c.id(), c.name(), c.status()))
					.orElse(null);
		return new MessageView(m.getId(), m.getConversationId(), people.get(m.getSenderId()),
				removed ? null : m.getBody(), removed ? null : m.getLinkUrl(), project, m.getCreatedAt(),
				m.getSenderId().equals(viewerId), removed);
	}

	private static String preview(Message m) {
		if (m.isRemovedByModeration()) {
			return "Message retiré par la modération";
		}
		return m.getBody().length() <= 120 ? m.getBody() : m.getBody().substring(0, 119) + "…";
	}

	private AccountSummary activeMember(String username) {
		return accounts.findByUsername(username)
			.filter(AccountSummary::active)
			.orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Membre introuvable."));
	}

	static String linkOrNull(String value) {
		if (!StringUtils.hasText(value)) {
			return null;
		}
		String url = value.strip();
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
			if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null && url.length() <= 500) {
				return url;
			}
		}
		catch (URISyntaxException ex) {
			// traité ci-dessous
		}
		throw ApiException.badRequest("INVALID_URL", "Le lien doit être une adresse http(s) valide.");
	}

	/** Comptes affichés, avec un cache le temps d'une requête. */
	private final class People {

		private final Map<UUID, MemberRef> cache = new HashMap<>();

		MemberRef get(UUID id) {
			return cache.computeIfAbsent(id, key -> accounts.findById(key)
				.map(a -> new MemberRef(a.id(), a.username(), a.displayName(), a.active()))
				.orElse(new MemberRef(key, null, "Compte supprimé", false)));
		}

	}

	public record MessageInput(String body, String linkUrl, UUID projectId) {
	}

	public record MemberRef(UUID id, String username, String displayName, boolean active) {
	}

	public record ProjectRef(UUID id, String name, String status) {
	}

	/**
	 * @param body null si le message a été retiré par la modération
	 * @param mine message envoyé par le lecteur
	 */
	public record MessageView(UUID id, UUID conversationId, MemberRef sender, String body, String linkUrl,
			ProjectRef project, Instant createdAt, boolean mine, boolean removedByModeration) {
	}

	public record ConversationView(UUID id, MemberRef with, String lastMessage, Instant lastMessageAt, long unread,
			boolean archived, boolean blocked) {
	}

	public record ConversationState(UUID id, long unread, boolean archived) {
	}

	public record BlockedView(MemberRef member, Instant since) {
	}

}
