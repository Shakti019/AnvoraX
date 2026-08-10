package com.anvorax.common.model;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import org.springframework.http.HttpStatus;

/**
 * Visibility rules that hold for every kind of content.
 */
public final class Visibilities {

	private Visibilities() {
	}

	/**
	 * Defaults an unset visibility to {@code PUBLIC} and rejects the one
	 * combination that cannot work: {@code FOLLOWERS} means "the people who
	 * follow this account", which has no meaning for a pseudonym nobody can
	 * follow.
	 *
	 * @param plural what the caller is publishing, e.g. {@code posts}, used in the error message
	 */
	public static Visibility resolve(IdentityContext identity, Visibility requested, String plural) {
		Visibility visibility = requested == null ? Visibility.PUBLIC : requested;
		if (visibility == Visibility.FOLLOWERS && identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY",
					"Anonymous " + plural + " cannot be limited to followers");
		}
		return visibility;
	}
}
