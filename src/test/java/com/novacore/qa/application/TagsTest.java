package com.novacore.qa.application;

import java.util.Arrays;
import java.util.List;

import com.novacore.shared.error.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TagsTest {

	@Test
	void normalizesCaseHashAndSpaces() {
		assertThat(Tags.normalize(List.of("#Spring Boot", "  JWT ", "c#", "node.js")))
			.containsExactly("spring-boot", "jwt", "c#", "node.js");
	}

	@Test
	void removesDuplicatesAndBlanks() {
		assertThat(Tags.normalize(Arrays.asList("Docker", "docker", "", null, "#docker")))
			.containsExactly("docker");
	}

	@Test
	void keepsAccentedLettersAndUnifiesUnicodeForms() {
		String decomposed = "sécurité"; // « sécurité » en forme décomposée (NFD)
		assertThat(Tags.normalize(List.of("Sécurité", decomposed))).containsExactly("sécurité");
	}

	@Test
	void rejectsInvalidCharacters() {
		assertThatThrownBy(() -> Tags.normalizeOne("<script>"))
			.isInstanceOf(ApiException.class)
			.extracting("code")
			.isEqualTo("INVALID_TAG");
	}

	@Test
	void rejectsTooLongTag() {
		assertThatThrownBy(() -> Tags.normalizeOne("a".repeat(31))).isInstanceOf(ApiException.class);
	}

	@Test
	void rejectsMoreThanFiveTags() {
		assertThatThrownBy(() -> Tags.normalize(List.of("a", "b", "c", "d", "e", "f")))
			.isInstanceOf(ApiException.class)
			.extracting("code")
			.isEqualTo("TOO_MANY_TAGS");
	}

}
