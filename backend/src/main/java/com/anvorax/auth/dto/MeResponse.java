package com.anvorax.auth.dto;

import com.anvorax.identity.model.IdentityMode;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

/**
 * The caller as the platform currently sees them.
 *
 * <p>When the active mode is {@code ANONYMOUS}, {@code email} and
 * {@code username} are deliberately null and {@code identityId} names the
 * anonymous row — the same shape any other module would see, so a mistake here
 * cannot leak the real account downstream.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MeResponse(UUID identityId, IdentityMode mode, String handle, String displayName, String avatarUrl,
		String email, String username, List<String> roles) {
}
