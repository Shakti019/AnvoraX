package com.anvorax.common.model;

import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Denormalised authorship snapshot stored on every content document.
 *
 * <p>This is the load-bearing piece of the Dual Identity System on the content
 * side: when a user posts anonymously, {@link #actorId} holds the
 * <em>anonymous identity id</em> and the real user id is never written to the
 * document at all. Re-identification therefore requires an explicit, audited
 * lookup through the mapping table — it cannot happen by accidentally
 * serialising a content record.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Author {

	/** Either a user id or an anonymous identity id, depending on {@link #mode}. */
	private String actorId;

	private IdentityMode mode;

	/** Username or anonymous handle, captured at creation time for cheap rendering. */
	private String handle;

	private String displayName;

	private String avatarUrl;

	public static Author from(IdentityContext identity) {
		return Author.builder()
				.actorId(identity.actorId().toString())
				.mode(identity.mode())
				.handle(identity.displayHandle())
				.displayName(identity.displayHandle())
				.build();
	}

	public boolean isAnonymous() {
		return mode == IdentityMode.ANONYMOUS;
	}
}
