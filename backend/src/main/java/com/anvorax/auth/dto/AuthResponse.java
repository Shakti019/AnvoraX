package com.anvorax.auth.dto;

import com.anvorax.identity.model.IdentityMode;
import com.anvorax.user.dto.UserResponse;

public record AuthResponse(String accessToken, String refreshToken, String tokenType, long expiresIn,
		IdentityMode mode, UserResponse user) {

	public static AuthResponse of(String accessToken, String refreshToken, long expiresIn, IdentityMode mode,
			UserResponse user) {
		return new AuthResponse(accessToken, refreshToken, "Bearer", expiresIn, mode, user);
	}
}
