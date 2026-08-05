package com.anvorax.security;

import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

	private static final String SECRET =
			"dGVzdC1vbmx5LXNlY3JldC1mb3ItdW5pdC10ZXN0cy1uZXZlci11c2VkLWluLXByb2QtMDEyMzQ1Njc4OQ==";

	private JwtService jwtService;

	@BeforeEach
	void setUp() {
		jwtService = new JwtService(
				new JwtProperties(SECRET, "anvorax", Duration.ofMinutes(15), Duration.ofDays(30)));
	}

	@Test
	void publicTokenRoundTripsWithoutAnAnonymousId() {
		UUID userId = UUID.randomUUID();

		String token = jwtService.issueAccessToken(IdentityContext.publicIdentity(userId, "shakti"),
				List.of("ROLE_USER"));
		Claims claims = jwtService.parse(token).orElseThrow();
		IdentityContext identity = jwtService.toIdentityContext(claims);

		assertThat(identity.userId()).isEqualTo(userId);
		assertThat(identity.mode()).isEqualTo(IdentityMode.PUBLIC);
		assertThat(identity.anonymousIdentityId()).isNull();
		assertThat(identity.actorId()).isEqualTo(userId);
	}

	@Test
	void anonymousTokenAttributesContentToTheAliasButStaysAnchoredToTheRealUser() {
		UUID userId = UUID.randomUUID();
		UUID anonymousId = UUID.randomUUID();

		String token = jwtService.issueAccessToken(
				IdentityContext.anonymousIdentity(userId, anonymousId, "shadow_fox_0421"), List.of("ROLE_USER"));
		IdentityContext identity = jwtService.toIdentityContext(jwtService.parse(token).orElseThrow());

		assertThat(identity.mode()).isEqualTo(IdentityMode.ANONYMOUS);
		assertThat(identity.isAnonymous()).isTrue();
		assertThat(identity.displayHandle()).isEqualTo("shadow_fox_0421");
		// Content is attributed to the alias...
		assertThat(identity.actorId()).isEqualTo(anonymousId);
		// ...while authorization and revocation still resolve to the real account.
		assertThat(identity.userId()).isEqualTo(userId);
	}

	@Test
	void tokenSignedWithAnotherKeyIsRejected() {
		JwtService other = new JwtService(new JwtProperties(
				"YW5vdGhlci1zZWNyZXQtdGhhdC1zaG91bGQtbm90LXZlcmlmeS1hbnl0aGluZy1oZXJlLTAxMjM0NTY3ODk=",
				"anvorax", Duration.ofMinutes(15), Duration.ofDays(30)));

		String foreign = other.issueAccessToken(
				IdentityContext.publicIdentity(UUID.randomUUID(), "mallory"), List.of("ROLE_ADMIN"));

		assertThat(jwtService.parse(foreign)).isEmpty();
	}

	@Test
	void tokenFromAnotherIssuerIsRejected() {
		JwtService other = new JwtService(
				new JwtProperties(SECRET, "someone-else", Duration.ofMinutes(15), Duration.ofDays(30)));

		String foreign = other.issueAccessToken(
				IdentityContext.publicIdentity(UUID.randomUUID(), "mallory"), List.of("ROLE_USER"));

		assertThat(jwtService.parse(foreign)).isEmpty();
	}

	@Test
	void expiredTokenIsRejected() {
		JwtService expiring = new JwtService(
				new JwtProperties(SECRET, "anvorax", Duration.ofSeconds(-60), Duration.ofDays(30)));

		String stale = expiring.issueAccessToken(
				IdentityContext.publicIdentity(UUID.randomUUID(), "shakti"), List.of("ROLE_USER"));

		assertThat(jwtService.parse(stale)).isEmpty();
	}

	@Test
	void garbageIsRejectedRatherThanThrowing() {
		assertThat(jwtService.parse("not-a-token")).isEmpty();
	}
}
