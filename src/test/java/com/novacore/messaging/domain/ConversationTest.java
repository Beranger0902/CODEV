package com.novacore.messaging.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ConversationTest {

	private static final Instant NOW = Instant.parse("2026-12-23T09:00:00Z");

	@Test
	void pairIsOrderedLikePostgresNotLikeJavaCompareTo() {
		UUID high = UUID.fromString("f0000000-0000-0000-0000-000000000000");
		UUID low = UUID.fromString("10000000-0000-0000-0000-000000000000");
		// UUID.compareTo compare des entiers signés : il range « f0… » avant « 10… », pas PostgreSQL.
		assertThat(high.compareTo(low)).isNegative();

		Conversation c = Conversation.between(high, low, NOW);

		assertThat(c.getParticipantA()).isEqualTo(low);
		assertThat(c.getParticipantB()).isEqualTo(high);
		assertThat(Conversation.orderedPair(high, low)).containsExactly(low, high);
	}

	@Test
	void eachParticipantHasItsOwnReadAndArchiveState() {
		UUID ana = UUID.randomUUID();
		UUID bru = UUID.randomUUID();
		Conversation c = Conversation.between(ana, bru, NOW);
		c.archive(ana, true);
		assertThat(c.isArchivedFor(ana)).isTrue();
		assertThat(c.isArchivedFor(bru)).isFalse();

		c.messageSent(bru, NOW.plusSeconds(5));

		assertThat(c.isArchivedFor(ana)).isFalse();
		assertThat(c.lastReadAt(bru)).isEqualTo(NOW.plusSeconds(5));
		assertThat(c.lastReadAt(ana)).isNull();
		assertThat(c.otherThan(ana)).isEqualTo(bru);
	}

}
