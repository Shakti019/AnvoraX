package com.anvorax.user.mapper;

import com.anvorax.common.model.Author;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.user.entity.User;

/**
 * Author snapshots taken straight from a {@link User}, for code that publishes
 * content on a real account's behalf rather than for a request's identity —
 * seeding and imports. Request paths use {@link Author#from} instead.
 */
public final class UserAuthors {

	private UserAuthors() {
	}

	public static Author of(User user) {
		return Author.builder()
				.actorId(user.getId().toString())
				.mode(IdentityMode.PUBLIC)
				.handle(user.getUsername())
				.displayName(user.getDisplayName())
				.avatarUrl(user.getAvatarUrl())
				.build();
	}
}
