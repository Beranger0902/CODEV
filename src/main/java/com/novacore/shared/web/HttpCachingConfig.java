package com.novacore.shared.web;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * Requêtes conditionnelles (catalogue §17, performances côté serveur) : les lectures de l'API portent un ETag
 * faible, et un client qui renvoie {@code If-None-Match} reçoit un 304 sans corps.
 * <p>
 * Spring Security interdit par défaut tout stockage ({@code no-store}), ce qui rend l'ETag inutile. Pour les
 * contenus consultables, on pose donc {@code private, no-cache} : le navigateur peut garder la réponse pour
 * lui seul mais doit la revalider à chaque fois. Les données personnelles ({@code /me}), l'administration,
 * la modération et l'authentification gardent {@code no-store} ; les images ont leurs propres en-têtes.
 * L'ETag est faible pour rester compatible avec la compression gzip.
 */
@Configuration(proxyBeanMethods = false)
class HttpCachingConfig {

	static final String REVALIDATE = "private, no-cache";

	@Bean
	FilterRegistrationBean<ShallowEtagHeaderFilter> etagFilter() {
		ShallowEtagHeaderFilter filter = new ApiEtagFilter();
		filter.setWriteWeakETag(true);
		FilterRegistrationBean<ShallowEtagHeaderFilter> registration = new FilterRegistrationBean<>(filter);
		// Après la limitation de débit, avant Spring Security (qui n'écrase pas un Cache-Control déjà posé).
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
		registration.addUrlPatterns("/api/*");
		return registration;
	}

	/** Lecture de contenu consultable : ni données personnelles, ni zone réservée, ni flux binaire. */
	static boolean revalidatable(String method, String path) {
		if (!"GET".equals(method) || !path.startsWith("/api/v1/")) {
			return false;
		}
		String rest = path.substring("/api/v1/".length());
		return !(rest.startsWith("me/") || rest.equals("me") || rest.startsWith("admin/")
				|| rest.startsWith("moderation/") || rest.startsWith("auth/") || rest.startsWith("post-images/")
				|| path.endsWith("/avatar") || path.endsWith("/print"));
	}

	static final class ApiEtagFilter extends ShallowEtagHeaderFilter {

		@Override
		protected boolean shouldNotFilter(HttpServletRequest request) {
			return !revalidatable(request.getMethod(), request.getRequestURI().substring(request.getContextPath().length()));
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			response.setHeader(HttpHeaders.CACHE_CONTROL, REVALIDATE);
			super.doFilterInternal(request, response, chain);
		}

	}

}
