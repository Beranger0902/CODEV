package com.novacore.qa.application;

import com.novacore.shared.error.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QaSupportTest {

	@ParameterizedTest
	@ValueSource(strings = { "https://docs.spring.io/spring-security/reference/", "http://example.com/a?b=c" })
	void acceptsHttpLinks(String url) {
		assertThat(QaSupport.httpUrlOrNull("  " + url + " ")).isEqualTo(url);
	}

	@ParameterizedTest
	@ValueSource(strings = { "javascript:alert(1)", "data:text/html,<b>x</b>", "ftp://example.com", "pas une url",
			"https://" })
	void rejectsOtherLinks(String url) {
		assertThatThrownBy(() -> QaSupport.httpUrlOrNull(url))
			.isInstanceOf(ApiException.class)
			.extracting("code")
			.isEqualTo("INVALID_SOURCE_URL");
	}

	@Test
	void blankSourceIsNull() {
		assertThat(QaSupport.httpUrlOrNull("   ")).isNull();
	}

	@Test
	void codeBlockKeepsIndentationButDropsSurroundingBlankLines() {
		assertThat(QaSupport.blockOrNull("\n  \n    return x;\n  }\n\n")).isEqualTo("    return x;\n  }");
	}

}
