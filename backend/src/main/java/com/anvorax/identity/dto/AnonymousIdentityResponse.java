package com.anvorax.identity.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Note the absence of any user reference — this shape is safe to return on
 * public surfaces.
 */
public record AnonymousIdentityResponse(UUID id, String handle, String avatarSeed, boolean active, Instant createdAt) {
}
