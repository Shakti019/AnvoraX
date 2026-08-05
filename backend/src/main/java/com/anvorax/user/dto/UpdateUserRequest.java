package com.anvorax.user.dto;

import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
		@Size(max = 80, message = "Display name must be at most 80 characters") String displayName,
		@Size(max = 512, message = "Avatar URL must be at most 512 characters") String avatarUrl,
		@Size(max = 500, message = "Bio must be at most 500 characters") String bio) {
}
