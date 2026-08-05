package com.anvorax.security;

import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues and verifies access tokens.
 *
 * <p>The {@code mode} / {@code aid} claims are what make identity switching
 * work: {@code sub} always names the real user (so authorization and revocation
 * stay anchored to a real account) while {@code mode} decides which face that
 * user is currently wearing.
 */
@Service
@Slf4j
public class JwtService {

	static final String CLAIM_MODE = "mode";
	static final String CLAIM_ANONYMOUS_ID = "aid";
	static final String CLAIM_HANDLE = "handle";
	static final String CLAIM_ROLES = "roles";

	private final JwtProperties properties;
	private final SecretKey signingKey;

	public JwtService(JwtProperties properties) {
		this.properties = properties;
		this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
	}

	public String issueAccessToken(IdentityContext identity, List<String> roles) {
		Instant now = Instant.now();
		var builder = Jwts.builder()
				.subject(identity.userId().toString())
				.issuer(properties.issuer())
				.issuedAt(Date.from(now))
				.expiration(Date.from(now.plus(properties.accessTokenTtl())))
				.claim(CLAIM_MODE, identity.mode().name())
				.claim(CLAIM_HANDLE, identity.displayHandle())
				.claim(CLAIM_ROLES, roles);
		if (identity.anonymousIdentityId() != null) {
			builder.claim(CLAIM_ANONYMOUS_ID, identity.anonymousIdentityId().toString());
		}
		return builder.signWith(signingKey).compact();
	}

	public Optional<Claims> parse(String token) {
		try {
			return Optional.of(Jwts.parser()
					.verifyWith(signingKey)
					.requireIssuer(properties.issuer())
					.build()
					.parseSignedClaims(token)
					.getPayload());
		} catch (JwtException | IllegalArgumentException ex) {
			log.debug("Rejected access token: {}", ex.getMessage());
			return Optional.empty();
		}
	}

	public IdentityContext toIdentityContext(Claims claims) {
		UUID userId = UUID.fromString(claims.getSubject());
		IdentityMode mode = IdentityMode.valueOf(claims.get(CLAIM_MODE, String.class));
		String anonymousId = claims.get(CLAIM_ANONYMOUS_ID, String.class);
		String handle = claims.get(CLAIM_HANDLE, String.class);
		return new IdentityContext(userId, mode, anonymousId == null ? null : UUID.fromString(anonymousId), handle);
	}

	public long accessTokenTtlSeconds() {
		return properties.accessTokenTtl().toSeconds();
	}
}
