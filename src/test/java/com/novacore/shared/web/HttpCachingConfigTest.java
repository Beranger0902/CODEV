package com.novacore.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HttpCachingConfigTest {

	@Test
	void publicReadsAreRevalidatable() {
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/questions")).isTrue();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/projects/42")).isTrue();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/catalog/technologies")).isTrue();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/profiles/ana")).isTrue();
	}

	@Test
	void personalReservedAndBinaryPathsAreNot() {
		assertThat(HttpCachingConfig.revalidatable("POST", "/api/v1/questions")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/me")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/me/notifications")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/admin/users")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/moderation/cases")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/profiles/ana/avatar")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/profiles/ana/print")).isFalse();
		assertThat(HttpCachingConfig.revalidatable("GET", "/api/v1/post-images/x")).isFalse();
	}

}
