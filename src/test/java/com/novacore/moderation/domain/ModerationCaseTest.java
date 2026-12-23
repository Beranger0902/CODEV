package com.novacore.moderation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import com.novacore.moderation.ReportTargetType;
import org.junit.jupiter.api.Test;

class ModerationCaseTest {

	private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

	private static ModerationCase newCase() {
		return ModerationCase.open(ReportTargetType.PROJECT, UUID.randomUUID(), UUID.randomUUID(), "Projet",
				"Description", null, NOW);
	}

	@Test
	void opensWithSnapshotAndTruncatesLongContent() {
		ModerationCase c = ModerationCase.open(ReportTargetType.QUESTION, UUID.randomUUID(), null, "  Titre  ",
				"x".repeat(5000), null, NOW);
		assertThat(c.isOpen()).isTrue();
		assertThat(c.getContentTitle()).isEqualTo("Titre");
		assertThat(c.getContentExcerpt()).hasSize(ModerationCase.MAX_EXCERPT).endsWith("…");
		assertThat(c.getFirstReportedAt()).isEqualTo(NOW);
	}

	@Test
	void dismissRecordsTheDecision() {
		ModerationCase c = newCase();
		UUID moderator = UUID.randomUUID();
		c.dismiss(moderator, "Pas d'infraction", NOW);
		assertThat(c.getStatus()).isEqualTo(CaseStatus.DISMISSED);
		assertThat(c.getDecidedBy()).isEqualTo(moderator);
		assertThat(c.getDecisionNote()).isEqualTo("Pas d'infraction");
	}

	@Test
	void aDecidedCaseCannotBeDecidedOrEscalatedAgain() {
		ModerationCase c = newCase();
		c.resolve(UUID.randomUUID(), "Spam", NOW, ContentAction.HIDDEN, null, null, true);
		assertThatThrownBy(() -> c.dismiss(UUID.randomUUID(), null, NOW)).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(c::escalate).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void onlyAHiddenContentCanBeRestored() {
		ModerationCase hidden = newCase();
		hidden.resolve(UUID.randomUUID(), "Spam", NOW, ContentAction.HIDDEN, null, null, false);
		hidden.markRestored();
		assertThat(hidden.getContentAction()).isEqualTo(ContentAction.RESTORED);
		assertThatThrownBy(hidden::markRestored).isInstanceOf(IllegalStateException.class);

		ModerationCase deleted = newCase();
		deleted.resolve(UUID.randomUUID(), "Spam", NOW, ContentAction.DELETED, null, null, false);
		assertThatThrownBy(deleted::markRestored).isInstanceOf(IllegalStateException.class);
	}

}
