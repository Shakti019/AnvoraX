package com.anvorax.identity.service;

import com.anvorax.identity.entity.AnonymousIdentity;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.security.JwtService;
import com.anvorax.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mints an access token for a chosen face of an account.
 *
 * <p>Lives in the identity module (rather than auth) so the dependency runs one
 * way — auth needs identity to log a user in, identity never needs auth.
 */
@Service
@RequiredArgsConstructor
public class IdentityTokenService {

	private final JwtService jwtService;
	private final AnonymousIdentityService anonymousIdentityService;

	public record IssuedAccessToken(String token, IdentityContext identity, long expiresIn) {
	}

	@Transactional
	public IssuedAccessToken issueFor(User user, IdentityMode mode) {
		IdentityContext identity;
		if (mode == IdentityMode.ANONYMOUS) {
			AnonymousIdentity anonymous = anonymousIdentityService.getOrCreateFor(user);
			identity = IdentityContext.anonymousIdentity(user.getId(), anonymous.getId(), anonymous.getHandle());
		} else {
			identity = IdentityContext.publicIdentity(user.getId(), user.getUsername());
		}

		var roles = user.getRoles().stream().map(role -> role.getName().name()).toList();
		return new IssuedAccessToken(jwtService.issueAccessToken(identity, roles), identity,
				jwtService.accessTokenTtlSeconds());
	}
}
