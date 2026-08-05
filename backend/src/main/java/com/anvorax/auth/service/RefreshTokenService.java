package com.anvorax.auth.service;

import com.anvorax.auth.entity.RefreshToken;
import com.anvorax.auth.repository.RefreshTokenRepository;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.security.JwtProperties;
import com.anvorax.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Issues, rotates and revokes opaque refresh tokens. Only digests are
 * persisted; the raw value exists solely in the response body.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

	private static final int TOKEN_BYTES = 32;

	private final RefreshTokenRepository refreshTokenRepository;
	private final JwtProperties jwtProperties;
	private final SecureRandom random = new SecureRandom();

	/** @return the raw token, which is never stored and cannot be recovered later. */
	@Transactional
	public String issue(User user, String deviceInfo) {
		byte[] bytes = new byte[TOKEN_BYTES];
		random.nextBytes(bytes);
		String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		refreshTokenRepository.save(RefreshToken.builder()
				.user(user)
				.tokenHash(hash(rawToken))
				.expiresAt(Instant.now().plus(jwtProperties.refreshTokenTtl()))
				.revoked(false)
				.deviceInfo(deviceInfo)
				.build());

		return rawToken;
	}

	@Transactional(readOnly = true)
	public RefreshToken requireUsable(String rawToken) {
		RefreshToken token = refreshTokenRepository.findByTokenHash(hash(rawToken))
				.orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
						"Refresh token is invalid"));
		if (!token.isUsable()) {
			throw new BusinessException(HttpStatus.UNAUTHORIZED, "EXPIRED_REFRESH_TOKEN",
					"Refresh token is expired or revoked");
		}
		return token;
	}

	@Transactional
	public void revoke(String rawToken) {
		refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(token -> {
			token.setRevoked(true);
			refreshTokenRepository.save(token);
		});
	}

	@Transactional
	public void revokeAllFor(User user) {
		refreshTokenRepository.revokeAllForUser(user);
	}

	private String hash(String rawToken) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is required but unavailable", ex);
		}
	}
}
