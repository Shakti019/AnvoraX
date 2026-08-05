package com.anvorax.common.model;

/**
 * Who may see a piece of content. Enforced in the service layer of every
 * content module via {@code VisibilityGuard}.
 */
public enum Visibility {

	/** Anyone, signed in or not. */
	PUBLIC,

	/** Only accounts that follow the author. Not available to anonymous authors. */
	FOLLOWERS,

	/** Only the author. */
	PRIVATE,

	/** Reachable by direct link but excluded from feeds, search and trending. */
	UNLISTED
}
