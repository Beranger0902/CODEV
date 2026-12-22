package com.novacore.profile.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import com.novacore.shared.error.ApiException;
import org.junit.jupiter.api.Test;

class PortfolioRulesTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

	@Test
	void acceptsHttpAndHttpsLinks() {
		assertThat(PortfolioRules.httpUrlOrNull("  https://github.com/codev/app ")).isEqualTo("https://github.com/codev/app");
		assertThat(PortfolioRules.httpUrlOrNull("http://demo.codev.africa")).isEqualTo("http://demo.codev.africa");
		assertThat(PortfolioRules.httpUrlOrNull("   ")).isNull();
		assertThat(PortfolioRules.httpUrlOrNull(null)).isNull();
	}

	@Test
	void rejectsDangerousOrMalformedLinks() {
		for (String url : List.of("javascript:alert(1)", "data:text/html,x", "ftp://files.example", "https://",
				"github.com/codev")) {
			assertThatThrownBy(() -> PortfolioRules.httpUrlOrNull(url)).isInstanceOf(ApiException.class)
				.hasFieldOrPropertyWithValue("code", "INVALID_URL");
		}
	}

	@Test
	void acceptsConsistentDates() {
		assertThatCode(() -> PortfolioRules.checkDates(null, null, TODAY)).doesNotThrowAnyException();
		assertThatCode(() -> PortfolioRules.checkDates(TODAY.minusYears(1), null, TODAY)).doesNotThrowAnyException();
		assertThatCode(() -> PortfolioRules.checkDates(TODAY.minusYears(1), TODAY, TODAY)).doesNotThrowAnyException();
	}

	@Test
	void rejectsFutureReversedOrOrphanEndDates() {
		assertInvalidDates(TODAY.plusDays(1), null);
		assertInvalidDates(TODAY.minusYears(1), TODAY.plusDays(1));
		assertInvalidDates(TODAY.minusDays(1), TODAY.minusDays(10));
		assertInvalidDates(null, TODAY.minusDays(1));
	}

	@Test
	void deduplicatesAndLimitsTechnologies() {
		UUID a = UUID.randomUUID();
		assertThat(PortfolioRules.distinctTechnologies(List.of(a, a))).containsExactly(a);
		assertThat(PortfolioRules.distinctTechnologies(null)).isEmpty();
		List<UUID> eleven = IntStream.range(0, 11).mapToObj(i -> UUID.randomUUID()).toList();
		assertThatThrownBy(() -> PortfolioRules.distinctTechnologies(eleven))
			.hasFieldOrPropertyWithValue("code", "TOO_MANY_TECHNOLOGIES");
		assertThatThrownBy(() -> PortfolioRules.distinctTechnologies(Arrays.asList(a, null)))
			.hasFieldOrPropertyWithValue("code", "UNKNOWN_TECHNOLOGY");
	}

	@Test
	void orderMustBeAPermutationOfExistingItems() {
		UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
		List<UUID> existing = List.of(a, b, c);
		assertThatCode(() -> PortfolioRules.checkOrder(List.of(c, a, b), existing)).doesNotThrowAnyException();
		for (List<UUID> bad : List.of(List.of(a, b), List.of(a, a, b), List.of(a, b, UUID.randomUUID()),
				new ArrayList<UUID>())) {
			assertThatThrownBy(() -> PortfolioRules.checkOrder(bad, existing))
				.hasFieldOrPropertyWithValue("code", "INVALID_ORDER");
		}
		assertThatThrownBy(() -> PortfolioRules.checkOrder(null, existing))
			.hasFieldOrPropertyWithValue("code", "INVALID_ORDER");
	}

	private static void assertInvalidDates(LocalDate start, LocalDate end) {
		assertThatThrownBy(() -> PortfolioRules.checkDates(start, end, TODAY)).isInstanceOf(ApiException.class)
			.hasFieldOrPropertyWithValue("code", "INVALID_DATES");
	}

}
