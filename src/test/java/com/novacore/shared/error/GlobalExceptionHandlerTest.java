package com.novacore.shared.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novacore.shared.web.RequestIdFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;

class GlobalExceptionHandlerTest {

	private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler(meters);

	@AfterEach
	void clearMdc() {
		MDC.clear();
	}

	@Test
	void unexpectedErrorIsCountedAndCarriesRequestIdWithoutInternalDetail() throws Exception {
		MDC.put(RequestIdFilter.MDC_KEY, "req-12345678");

		ProblemDetail problem = handler.handleUnexpected(new IllegalStateException("détail interne secret"));

		assertThat(problem.getStatus()).isEqualTo(500);
		assertThat(problem.getProperties()).containsEntry("code", "INTERNAL_ERROR")
			.containsEntry("requestId", "req-12345678");
		assertThat(problem.getDetail()).doesNotContain("secret");
		assertThat(meters.counter("novacore.errors.unexpected", "exception", "IllegalStateException").count())
			.isEqualTo(1);
	}

	@Test
	void securityRefusalsAreLeftToSpringSecurity() {
		assertThatThrownBy(() -> handler.handleUnexpected(new AccessDeniedException("non")))
			.isInstanceOf(AccessDeniedException.class);
		assertThat(meters.getMeters()).isEmpty();
	}

}
