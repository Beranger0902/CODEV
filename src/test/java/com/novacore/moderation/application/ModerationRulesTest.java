package com.novacore.moderation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import com.novacore.moderation.domain.ReportReason;
import org.junit.jupiter.api.Test;

class ModerationRulesTest {

	private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

	private static final Moderator MODERATOR = new Moderator(UUID.randomUUID(), false);

	private static final Moderator ADMIN = new Moderator(UUID.randomUUID(), true);

	@Test
	void noSuspensionRequested() {
		assertThat(ModerationRules.suspensionEnd(null, false, MODERATOR, NOW)).isNull();
	}

	@Test
	void moderatorSuspendsUpToThirtyDays() {
		assertThat(ModerationRules.suspensionEnd(7, false, MODERATOR, NOW)).isEqualTo(NOW.plus(Duration.ofDays(7)));
		assertThat(ModerationRules.suspensionEnd(30, false, MODERATOR, NOW)).isEqualTo(NOW.plus(Duration.ofDays(30)));
		assertThatThrownBy(() -> ModerationRules.suspensionEnd(31, false, MODERATOR, NOW))
			.hasFieldOrPropertyWithValue("code", "INVALID_SUSPENSION");
		assertThatThrownBy(() -> ModerationRules.suspensionEnd(0, false, MODERATOR, NOW))
			.hasFieldOrPropertyWithValue("code", "INVALID_SUSPENSION");
	}

	@Test
	void adminGoesFurtherAndAloneCanBan() {
		assertThat(ModerationRules.suspensionEnd(365, false, ADMIN, NOW)).isEqualTo(NOW.plus(Duration.ofDays(365)));
		assertThatThrownBy(() -> ModerationRules.suspensionEnd(366, false, ADMIN, NOW))
			.hasFieldOrPropertyWithValue("code", "INVALID_SUSPENSION");
		assertThat(ModerationRules.suspensionEnd(null, true, ADMIN, NOW)).isEqualTo(Instant.MAX);
		assertThatThrownBy(() -> ModerationRules.suspensionEnd(null, true, MODERATOR, NOW))
			.hasFieldOrPropertyWithValue("code", "PERMANENT_BAN_ADMIN_ONLY");
	}

	@Test
	void durationAndBanAreExclusive() {
		assertThatThrownBy(() -> ModerationRules.suspensionEnd(7, true, ADMIN, NOW))
			.hasFieldOrPropertyWithValue("code", "INVALID_SUSPENSION");
	}

	@Test
	void otherReasonRequiresDetails() {
		assertThatThrownBy(() -> ModerationRules.checkDetails(ReportReason.OTHER, null))
			.hasFieldOrPropertyWithValue("code", "DETAILS_REQUIRED");
		assertThatThrownBy(() -> ModerationRules.checkDetails(ReportReason.OTHER, "  court  "))
			.hasFieldOrPropertyWithValue("code", "DETAILS_REQUIRED");
		assertThatCode(() -> ModerationRules.checkDetails(ReportReason.OTHER, "Offre d'emploi frauduleuse"))
			.doesNotThrowAnyException();
		assertThatCode(() -> ModerationRules.checkDetails(ReportReason.SPAM, null)).doesNotThrowAnyException();
	}

	@Test
	void dominantReasonIsTheMostFrequentWithStableTieBreak() {
		Map<ReportReason, Long> counts = new EnumMap<>(ReportReason.class);
		assertThat(ModerationRules.dominantReason(counts)).isNull();
		counts.put(ReportReason.HARASSMENT, 2L);
		counts.put(ReportReason.SPAM, 1L);
		assertThat(ModerationRules.dominantReason(counts)).isEqualTo(ReportReason.HARASSMENT);
		counts.put(ReportReason.SPAM, 2L);
		assertThat(ModerationRules.dominantReason(counts)).isEqualTo(ReportReason.SPAM);
	}

}
