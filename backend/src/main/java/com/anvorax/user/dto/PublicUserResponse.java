package com.anvorax.user.dto;

import java.util.UUID;

/**
 * What other users are allowed to see. Deliberately omits email and status.
 */
public record PublicUserResponse(UUID id, String username, String displayName, String avatarUrl, String bio) {
}
