package com.anvorax.identity.model;

/**
 * The two faces a user can act under. Every piece of content in AnvoraX is
 * attributed to one of these, never to both at once.
 */
public enum IdentityMode {

	/** Acting as the real, named account. */
	PUBLIC,

	/** Acting through the account's anonymous alter ego. */
	ANONYMOUS
}
