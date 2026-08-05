package com.anvorax.identity.model;

import java.util.UUID;

/**
 * The active identity for the current request, decoded from the access token.
 *
 * <p>{@link #actorId()} is the single value downstream modules (post, comment,
 * chat, ...) should attribute content to. They never need to branch on the
 * mode, which is what keeps anonymity from leaking through the domain layer.
 */
public record IdentityContext(UUID userId, IdentityMode mode, UUID anonymousIdentityId, String displayHandle) {

	public static IdentityContext publicIdentity(UUID userId, String username) {
		return new IdentityContext(userId, IdentityMode.PUBLIC, null, username);
	}

	public static IdentityContext anonymousIdentity(UUID userId, UUID anonymousIdentityId, String handle) {
		return new IdentityContext(userId, IdentityMode.ANONYMOUS, anonymousIdentityId, handle);
	}

	public boolean isAnonymous() {
		return mode == IdentityMode.ANONYMOUS;
	}

	/** Id that owns any content created during this request. */
	public UUID actorId() {
		return isAnonymous() ? anonymousIdentityId : userId;
	}
}
