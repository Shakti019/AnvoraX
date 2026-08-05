package com.anvorax.identity.dto;

import com.anvorax.identity.model.IdentityMode;

/**
 * Switching returns a fresh access token only — the refresh token is unchanged
 * because it stays bound to the real user regardless of the active face.
 */
public record SwitchIdentityResponse(String accessToken, String tokenType, long expiresIn, IdentityMode mode,
		String displayHandle) {
}
