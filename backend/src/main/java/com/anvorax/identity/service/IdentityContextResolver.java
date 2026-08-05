package com.anvorax.identity.service;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.identity.model.IdentityContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * The one place downstream modules should go to learn who is acting.
 *
 * <p>Reads the {@link IdentityContext} that {@code JwtAuthenticationFilter}
 * attached to the current authentication. Modules that create content should
 * prefer {@link #requireActorId()} over {@link #requireUserId()} so anonymous
 * attribution is preserved automatically.
 */
@Component
public class IdentityContextResolver {

	public Optional<IdentityContext> current() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getDetails() instanceof IdentityContext context) {
			return Optional.of(context);
		}
		return Optional.empty();
	}

	public IdentityContext require() {
		return current().orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "NO_IDENTITY",
				"No active identity on this request"));
	}

	/** The real, accountable account behind the request. */
	public UUID requireUserId() {
		return require().userId();
	}

	/** Who any content created by this request belongs to. */
	public UUID requireActorId() {
		return require().actorId();
	}
}
