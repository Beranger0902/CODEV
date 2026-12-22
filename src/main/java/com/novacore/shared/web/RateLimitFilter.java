package com.novacore.shared.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limite les tentatives abusives par adresse IP : un plafond global sur l'API, et des plafonds serrés
 * sur les routes sensibles (connexion, inscription, envois d'e-mails, jetons). Placé avant la sécurité
 * pour épargner aussi la validation des jetons. Réponse : 429, {@code Retry-After} et ProblemDetail.
 */
class RateLimitFilter extends OncePerRequestFilter {

	private static final Duration MINUTE = Duration.ofMinutes(1);

	private static final Duration HOUR = Duration.ofHours(1);

	private final FixedWindowRateLimiter limiter;

	private final List<Rule> rules;

	private final int globalPerMinute;

	RateLimitFilter(FixedWindowRateLimiter limiter, RateLimitProperties properties) {
		this.limiter = limiter;
		this.rules = List.of(
				new Rule("login", "/api/v1/auth/login", properties.loginPerMinute(), MINUTE),
				new Rule("register", "/api/v1/auth/register", properties.registerPerHour(), HOUR),
				new Rule("email", "/api/v1/auth/password/forgot", properties.emailPerHour(), HOUR),
				new Rule("email", "/api/v1/auth/verify-email/resend", properties.emailPerHour(), HOUR),
				new Rule("token", "/api/v1/auth/verify-email", properties.tokenPerHour(), HOUR),
				new Rule("token", "/api/v1/auth/password/reset", properties.tokenPerHour(), HOUR),
				new Rule("token", "/api/v1/auth/email-change/confirm", properties.tokenPerHour(), HOUR),
				new Rule("refresh", "/api/v1/auth/refresh", properties.refreshPerMinute(), MINUTE));
		this.globalPerMinute = properties.globalPerMinute();
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String ip = request.getRemoteAddr();
		long retryAfter = limiter.tryAcquire("global:" + ip, globalPerMinute, MINUTE);
		if (retryAfter == 0 && "POST".equals(request.getMethod())) {
			String path = request.getRequestURI();
			for (Rule rule : rules) {
				if (rule.path().equals(path)) {
					// Le groupe partage le compteur (ex. « email » : mot de passe oublié + renvoi de vérification).
					retryAfter = limiter.tryAcquire(rule.group() + ":" + ip, rule.limit(), rule.window());
					break;
				}
			}
		}
		if (retryAfter > 0) {
			reject(response, retryAfter);
			return;
		}
		chain.doFilter(request, response);
	}

	private static void reject(HttpServletResponse response, long retryAfterSeconds) throws IOException {
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter()
			.write("{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,"
					+ "\"detail\":\"Trop de requêtes. Réessayez dans " + retryAfterSeconds + " secondes.\","
					+ "\"code\":\"RATE_LIMITED\"}");
	}

	private record Rule(String group, String path, int limit, Duration window) {
	}

}
