package com.anvorax.security;

import com.anvorax.common.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final AnvoraXUserDetailsService userDetailsService;
	private final CorsConfigurationSource corsConfigurationSource;
	private final ObjectMapper objectMapper;

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

	@Bean
	DaoAuthenticationProvider daoAuthenticationProvider(PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh")
						.permitAll()
						.requestMatchers("/api/v1/health/**", "/error").permitAll()
						// Actuator health is what the reverse proxy, the container
						// runtime and any uptime monitor poll. Behind this chain it
						// answered 401, so every probe read as "service down" and a
						// restart loop was one healthcheck directive away. Only
						// health and info are exposed at all (see the prod profile),
						// and health shows no details.
						.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
						// Media is fetched by <img>/<video>, which cannot carry an
						// Authorization header — locking this down makes every
						// uploaded photo and video render as a broken tag.
						.requestMatchers(HttpMethod.GET, "/media/**").permitAll()
						.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
						.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
						.requestMatchers("/api/v1/moderation/**").hasAnyRole("MODERATOR", "ADMIN")
						.anyRequest().authenticated())
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint((request, response, ex) ->
								writeError(response, request.getRequestURI(), HttpStatus.UNAUTHORIZED,
										"UNAUTHORIZED", "Authentication is required to access this resource"))
						.accessDeniedHandler((request, response, ex) ->
								writeError(response, request.getRequestURI(), HttpStatus.FORBIDDEN,
										"ACCESS_DENIED", "You do not have permission to perform this action")))
				.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
				.build();
	}

	private void writeError(jakarta.servlet.http.HttpServletResponse response, String path, HttpStatus status,
			String code, String message) throws java.io.IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(code, message, path));
	}
}
