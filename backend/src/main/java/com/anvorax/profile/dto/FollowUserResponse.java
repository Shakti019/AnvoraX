package com.anvorax.profile.dto;

import java.time.Instant;
import java.util.UUID;

public record FollowUserResponse(UUID userId, String username, String displayName, String avatarUrl,
		boolean subscribed, boolean closeFriend, Instant since) {
}
