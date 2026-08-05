package com.anvorax.user.dto;

import com.anvorax.user.entity.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String username, String email, String displayName, String avatarUrl, String bio,
		boolean emailVerified, UserStatus status, Instant createdAt) {
}
