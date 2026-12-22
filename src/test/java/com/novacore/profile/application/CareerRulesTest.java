package com.novacore.profile.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class CareerRulesTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

	@Test
	void textIsTrimmedRequiredAndBounded() {
		assertThat(CareerRules.requireText("  ESGIS  ", 120, "X", "L'établissement")).isEqualTo("ESGIS");
		assertThat(CareerRules.optionalText("   ", 120, "X", "Le diplôme")).isNull();
		assertThatThrownBy(() -> CareerRules.requireText(" ", 120, "INVALID_EDUCATION", "L'établissement"))
			.hasFieldOrPropertyWithValue("code", "INVALID_EDUCATION");
		assertThatThrownBy(() -> CareerRules.requireText("x".repeat(121), 120, "INVALID_EDUCATION", "L'établissement"))
			.hasFieldOrPropertyWithValue("code", "INVALID_EDUCATION");
	}

	@Test
	void experienceNeedsAStartAndAConsistentEnd() {
		assertThatCode(() -> CareerRules.checkExperienceDates(TODAY.minusYears(2), null, TODAY))
			.doesNotThrowAnyException();
		assertThatThrownBy(() -> CareerRules.checkExperienceDates(null, null, TODAY))
			.hasFieldOrPropertyWithValue("code", "INVALID_DATES");
		assertThatThrownBy(() -> CareerRules.checkExperienceDates(TODAY.minusYears(1), TODAY.minusYears(2), TODAY))
			.hasFieldOrPropertyWithValue("code", "INVALID_DATES");
	}

	@Test
	void certificationMayExpireInTheFutureButNotBeIssuedThere() {
		assertThatCode(() -> CareerRules.checkCertificationDates(TODAY.minusYears(1), TODAY.plusYears(2), TODAY))
			.doesNotThrowAnyException();
		assertThatThrownBy(() -> CareerRules.checkCertificationDates(TODAY.plusDays(1), null, TODAY))
			.hasFieldOrPropertyWithValue("code", "INVALID_DATES");
		assertThatThrownBy(() -> CareerRules.checkCertificationDates(TODAY.minusYears(1), TODAY.minusYears(2), TODAY))
			.hasFieldOrPropertyWithValue("code", "INVALID_DATES");
	}

	@Test
	void listsAreBounded() {
		assertThatCode(() -> CareerRules.checkCount(20, 20, "TOO_MANY", "formations")).doesNotThrowAnyException();
		assertThatThrownBy(() -> CareerRules.checkCount(21, 20, "TOO_MANY", "formations"))
			.hasFieldOrPropertyWithValue("code", "TOO_MANY");
	}

}
