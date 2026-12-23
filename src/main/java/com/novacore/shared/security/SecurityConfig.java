package com.novacore.shared.security;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * API sans état : chaque requête porte un jeton d'accès JWT signé (HS256) dans l'en-tête Authorization.
 * Les autorisations fines par ressource se font avec {@code @PreAuthorize} dans les services.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfig {

	private static final int MIN_SECRET_BYTES = 32;

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
		http.csrf(csrf -> csrf.disable()) // pas de cookie d'authentification : CSRF non applicable
			.cors(Customizer.withDefaults())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/api/v1/auth/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/catalog/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/profiles", "/api/v1/profiles/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/search", "/api/v1/search/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/announcements", "/api/v1/legal", "/api/v1/legal/*").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/badges").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/feed", "/api/v1/posts/**",
						"/api/v1/post-images/**", "/api/v1/users/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/communities", "/api/v1/communities/**",
						"/api/v1/community-posts/**").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/projects", "/api/v1/projects/*").permitAll()
				.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/v1/questions", "/api/v1/questions/**").permitAll()
				.requestMatchers("/api/v1/moderation/**").hasAnyRole("MODERATOR", "ADMIN")
				.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
				.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
				.requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
				.requestMatchers("/error").permitAll()
				.anyRequest().authenticated())
			.oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
		return http.build();
	}

	@Bean
	JwtEncoder jwtEncoder(SecurityProperties properties) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey(properties)));
	}

	/**
	 * Signature, expiration et émetteur, puis les validateurs fournis par les modules (identity vérifie que
	 * la session du jeton est toujours ouverte) : le socle n'a pas à connaître ces modules.
	 */
	@Bean
	JwtDecoder jwtDecoder(SecurityProperties properties, ObjectProvider<OAuth2TokenValidator<Jwt>> moduleValidators) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey(properties))
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
		validators.add(JwtValidators.createDefaultWithIssuer(properties.jwt().issuer()));
		moduleValidators.orderedStream().forEach(validators::add);
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
		return decoder;
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		// BCrypt par défaut, avec préfixe {id} : permet de migrer vers Argon2 sans invalider les comptes.
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
		CorsConfiguration cors = new CorsConfiguration();
		cors.setAllowedOrigins(properties.cors().allowedOrigins());
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Accept-Language"));
		cors.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", cors);
		return source;
	}

	/** Les rôles du claim {@code roles} deviennent des autorités {@code ROLE_*}. */
	private static JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName("roles");
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

	private static SecretKey signingKey(SecurityProperties properties) {
		String secret = properties.jwt().secret();
		if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
			throw new IllegalStateException(
					"NOVACORE_JWT_SECRET doit être défini et contenir au moins " + MIN_SECRET_BYTES + " octets.");
		}
		return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

}
