package com.novacore.messaging.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** Conversation privée entre deux membres ; chacun a son propre état de lecture et d'archivage. */
@Entity
@Table(name = "conversations")
public class Conversation {

	@Id
	private UUID id;

	@Column(name = "participant_a", nullable = false, updatable = false)
	private UUID participantA;

	@Column(name = "participant_b", nullable = false, updatable = false)
	private UUID participantB;

	/** Membre qui a écrit le premier (limite anti-spam des premiers contacts). */
	@Column(nullable = false, updatable = false)
	private UUID startedBy;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant lastMessageAt;

	private Instant aLastReadAt;

	private Instant bLastReadAt;

	@Column(nullable = false)
	private boolean aArchived;

	@Column(nullable = false)
	private boolean bArchived;

	@Version
	private long version;

	protected Conversation() {
	}

	/**
	 * Les deux membres sont rangés dans un ordre fixe : une seule conversation par paire.
	 * {@code first} est celui qui écrit le premier message.
	 */
	public static Conversation between(UUID first, UUID second, Instant now) {
		Conversation c = new Conversation();
		c.id = UUID.randomUUID();
		c.startedBy = first;
		boolean ordered = before(first, second);
		c.participantA = ordered ? first : second;
		c.participantB = ordered ? second : first;
		c.createdAt = now;
		c.lastMessageAt = now;
		return c;
	}

	public static UUID[] orderedPair(UUID first, UUID second) {
		return before(first, second) ? new UUID[] { first, second } : new UUID[] { second, first };
	}

	/**
	 * Ordre identique à celui de PostgreSQL (octets non signés), contrairement à {@link UUID#compareTo}
	 * qui compare des entiers signés : la forme texte en hexadécimal donne le même ordre que la base.
	 */
	static boolean before(UUID first, UUID second) {
		return first.toString().compareTo(second.toString()) < 0;
	}

	public boolean involves(UUID userId) {
		return participantA.equals(userId) || participantB.equals(userId);
	}

	public UUID otherThan(UUID userId) {
		return participantA.equals(userId) ? participantB : participantA;
	}

	/** Nouveau message : l'expéditeur l'a lu, et la conversation ressort des archives des deux côtés. */
	public void messageSent(UUID senderId, Instant now) {
		lastMessageAt = now;
		markRead(senderId, now);
		aArchived = false;
		bArchived = false;
	}

	public void markRead(UUID userId, Instant now) {
		if (participantA.equals(userId)) {
			aLastReadAt = now;
		}
		else if (participantB.equals(userId)) {
			bLastReadAt = now;
		}
	}

	public void archive(UUID userId, boolean archived) {
		if (participantA.equals(userId)) {
			aArchived = archived;
		}
		else if (participantB.equals(userId)) {
			bArchived = archived;
		}
	}

	public Instant lastReadAt(UUID userId) {
		return participantA.equals(userId) ? aLastReadAt : bLastReadAt;
	}

	public boolean isArchivedFor(UUID userId) {
		return participantA.equals(userId) ? aArchived : bArchived;
	}

	public UUID getId() {
		return id;
	}

	public UUID getParticipantA() {
		return participantA;
	}

	public UUID getParticipantB() {
		return participantB;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getLastMessageAt() {
		return lastMessageAt;
	}

}
