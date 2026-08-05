package com.anvorax.security;

import com.anvorax.identity.model.IdentityContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Turns a bearer token into an authenticated principal, attaching the decoded
 * {@link IdentityContext} as the authentication details so downstream code can
 * tell which face the caller is wearing.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtService jwtService;
	private final AnvoraXUserDetailsService userDetailsService;

	@Override
	protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
			@NonNull FilterChain filterChain) throws ServletException, IOException {

		String header = request.getHeader("Authorization");
		if (header == null || !header.startsWith(BEARER_PREFIX)
				|| SecurityContextHolder.getContext().getAuthentication() != null) {
			filterChain.doFilter(request, response);
			return;
		}

		jwtService.parse(header.substring(BEARER_PREFIX.length())).ifPresent(claims -> {
			try {
				IdentityContext identity = jwtService.toIdentityContext(claims);
				AnvoraXUserDetails principal = userDetailsService.loadById(identity.userId());
				if (!principal.isEnabled()) {
					return;
				}
				var authentication = new UsernamePasswordAuthenticationToken(principal, null,
						principal.getAuthorities());
				authentication.setDetails(identity);
				SecurityContextHolder.getContext().setAuthentication(authentication);
			} catch (UsernameNotFoundException | IllegalArgumentException ex) {
				logger.debug("Token referenced an unusable principal: " + ex.getMessage());
			}
		});

		filterChain.doFilter(request, response);
	}
}
