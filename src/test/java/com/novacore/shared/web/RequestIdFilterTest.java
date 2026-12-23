package com.novacore.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

	private final RequestIdFilter filter = new RequestIdFilter();

	@Test
	void keepsSafeIncomingIdAndExposesItDuringTheRequest() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "abc-123_XYZ");
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicReference<String> seen = new AtomicReference<>();

		filter.doFilter(request, response, (req, res) -> seen.set(RequestIdFilter.current()));

		assertThat(seen.get()).isEqualTo("abc-123_XYZ");
		assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("abc-123_XYZ");
		assertThat(RequestIdFilter.current()).isNull();
	}

	@Test
	void replacesUnsafeIncomingId() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "bad id\r\ninjected");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, (req, res) -> {
		});

		assertThat(response.getHeader(RequestIdFilter.HEADER)).hasSize(36).doesNotContain(" ");
	}

}
