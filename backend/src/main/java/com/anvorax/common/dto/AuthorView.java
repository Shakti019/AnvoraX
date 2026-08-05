package com.anvorax.common.dto;

import com.anvorax.common.model.Author;
import com.anvorax.identity.model.IdentityMode;

/**
 * The only shape an author is ever serialized in. There is no field here that
 * could carry a real user id for an anonymous author.
 */
public record AuthorView(String actorId, String handle, String displayName, String avatarUrl, boolean anonymous) {

	public static AuthorView from(Author author) {
		if (author == null) {
			return null;
		}
		return new AuthorView(author.getActorId(), author.getHandle(),
				author.getDisplayName() != null ? author.getDisplayName() : author.getHandle(),
				author.getAvatarUrl(), author.getMode() == IdentityMode.ANONYMOUS);
	}
}
