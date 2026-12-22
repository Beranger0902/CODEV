package com.novacore.feed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.novacore.feed.application.FeedRules.Cursor;
import com.novacore.feed.domain.PostCategory;
import org.junit.jupiter.api.Test;

class FeedRulesTest {

	@Test
	void cursorRoundTripKeepsNanosecondsAndId() {
		Instant at = Instant.parse("2026-12-22T10:15:30.123456Z");
		UUID id = UUID.randomUUID();
		Cursor cursor = FeedRules.decode(FeedRules.encode(at, id));
		assertThat(cursor.publishedAt()).isEqualTo(at);
		assertThat(cursor.id()).isEqualTo(id);
	}

	@Test
	void missingCursorStartsAtTheTopAndGarbageIsRejected() {
		assertThat(FeedRules.decode(null)).isEqualTo(FeedRules.START);
		assertThat(FeedRules.decode(" ")).isEqualTo(FeedRules.START);
		assertThatThrownBy(() -> FeedRules.decode("pas-un-curseur"))
			.hasFieldOrPropertyWithValue("code", "INVALID_CURSOR");
	}

	@Test
	void pageSizeIsBounded() {
		assertThat(FeedRules.pageSize(0)).isEqualTo(20);
		assertThat(FeedRules.pageSize(500)).isEqualTo(FeedRules.MAX_PAGE);
		assertThat(FeedRules.pageSize(10)).isEqualTo(10);
	}

	@Test
	void linksMustBeWebAddresses() {
		assertThat(FeedRules.linkOrNull(" https://spring.io/guides ")).isEqualTo("https://spring.io/guides");
		assertThat(FeedRules.linkOrNull("")).isNull();
		assertThatThrownBy(() -> FeedRules.linkOrNull("javascript:alert(1)"))
			.hasFieldOrPropertyWithValue("code", "INVALID_URL");
	}

	@Test
	void idsAreDeduplicatedAndBounded() {
		UUID a = UUID.randomUUID();
		assertThat(FeedRules.distinct(Arrays.asList(a, a, null), 4, "X", "trop")).containsExactly(a);
		List<UUID> five = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
				UUID.randomUUID());
		assertThatThrownBy(() -> FeedRules.distinct(five, 4, "TOO_MANY_IMAGES", "trop"))
			.hasFieldOrPropertyWithValue("code", "TOO_MANY_IMAGES");
	}

	@Test
	void enumsHaveDefaultsAndRejectUnknownValues() {
		assertThat(FeedRules.parse(PostCategory.class, null, PostCategory.GENERAL, "X")).isEqualTo(PostCategory.GENERAL);
		assertThat(FeedRules.parse(PostCategory.class, "showcase", PostCategory.GENERAL, "X"))
			.isEqualTo(PostCategory.SHOWCASE);
		assertThatThrownBy(() -> FeedRules.parse(PostCategory.class, "SPAM", null, "INVALID_CATEGORY"))
			.hasFieldOrPropertyWithValue("code", "INVALID_CATEGORY");
	}

}
