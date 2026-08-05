package com.anvorax.auth.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A long-lived session handle. Only the SHA-256 digest of the token is stored,
 * so a database leak cannot be replayed against the API. The raw token is
 * 256 bits of secure randomness, which is why a fast digest is sufficient here
 * (there is nothing to brute-force) and lets us look the row up by index.
 *
 * <p>Refresh tokens are always bound to the real user, never to an anonymous
 * identity — switching modes must not be able to escape session revocation.
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshToken extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "token_hash", nullable = false, unique = true, length = 64)
	private String tokenHash;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(nullable = false)
	@Builder.Default
	private boolean revoked = false;

	@Column(name = "device_info", length = 512)
	private String deviceInfo;

	public boolean isUsable() {
		return !revoked && expiresAt.isAfter(Instant.now());
	}
}
