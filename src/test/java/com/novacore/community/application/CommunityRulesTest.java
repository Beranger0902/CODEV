package com.novacore.community.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novacore.community.domain.JoinPolicy;
import org.junit.jupiter.api.Test;

class CommunityRulesTest {

	@Test
	void slugsAreAsciiLowercaseAndDashed() {
		assertThat(CommunityRules.slugify("Développeurs Java de Cotonou")).isEqualTo("developpeurs-java-de-cotonou");
		assertThat(CommunityRules.slugify("  IA & Data — Lomé !  ")).isEqualTo("ia-data-lome");
		assertThat(CommunityRules.slugify("!!!")).isEqualTo("communaute");
		assertThat(CommunityRules.slugify("x".repeat(100))).hasSize(70);
	}

	@Test
	void countryCodesAreNormalized() {
		assertThat(CommunityRules.country(" bj ")).isEqualTo("BJ");
		assertThat(CommunityRules.country("")).isNull();
		assertThatThrownBy(() -> CommunityRules.country("BEN")).hasFieldOrPropertyWithValue("code", "INVALID_COUNTRY");
	}

	@Test
	void textBoundsAndEnums() {
		assertThat(CommunityRules.requireText("  Java  ", 3, 100, "X", "Le nom")).isEqualTo("Java");
		assertThatThrownBy(() -> CommunityRules.requireText("ab", 3, 100, "INVALID_NAME", "Le nom"))
			.hasFieldOrPropertyWithValue("code", "INVALID_NAME");
		assertThat(CommunityRules.parse(JoinPolicy.class, "approval", JoinPolicy.OPEN, "X")).isEqualTo(JoinPolicy.APPROVAL);
		assertThat(CommunityRules.parse(JoinPolicy.class, null, JoinPolicy.OPEN, "X")).isEqualTo(JoinPolicy.OPEN);
		assertThatThrownBy(() -> CommunityRules.parse(JoinPolicy.class, "SECRET", JoinPolicy.OPEN, "INVALID_POLICY"))
			.hasFieldOrPropertyWithValue("code", "INVALID_POLICY");
	}

	@Test
	void linksMustBeWebAddresses() {
		assertThat(CommunityRules.linkOrNull("https://spring.io")).isEqualTo("https://spring.io");
		assertThatThrownBy(() -> CommunityRules.linkOrNull("javascript:alert(1)"))
			.hasFieldOrPropertyWithValue("code", "INVALID_URL");
	}

}
