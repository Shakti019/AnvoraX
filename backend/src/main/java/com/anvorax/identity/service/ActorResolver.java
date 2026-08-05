package com.anvorax.identity.service;

import com.anvorax.identity.model.IdentityMode;
import com.anvorax.identity.repository.AnonymousIdentityRepository;
import com.anvorax.user.entity.User;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Turns an opaque actor id back into whatever the caller is allowed to see.
 *
 * <p>Two very different operations live here, and the difference matters:
 *
 * <ul>
 *   <li>{@link #describe(UUID)} is safe for anyone — it returns only what is
 *       already public (a handle and a mode).</li>
 *   <li>{@link #ownerUserIdForSystem(UUID)} pierces the pseudonym. It is for
 *       machine-to-machine plumbing only — routing a notification back to the
 *       inbox of the person who wrote the post. No human sees the result, so it
 *       is deliberately <em>not</em> audited; human de-anonymization goes
 *       through {@link AnonymousIdentityService#resolveToUserId} which always
 *       writes an audit record.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ActorResolver {

	private final UserRepository userRepository;
	private final AnonymousIdentityRepository anonymousIdentityRepository;

	public record ActorView(UUID actorId, IdentityMode mode, String handle, String displayName, String avatarUrl) {
	}

	@Transactional(readOnly = true)
	public Optional<ActorView> describe(UUID actorId) {
		if (actorId == null) {
			return Optional.empty();
		}
		Optional<User> user = userRepository.findById(actorId);
		if (user.isPresent()) {
			User u = user.get();
			return Optional.of(new ActorView(actorId, IdentityMode.PUBLIC, u.getUsername(),
					u.getDisplayName() != null ? u.getDisplayName() : u.getUsername(), u.getAvatarUrl()));
		}
		return anonymousIdentityRepository.findById(actorId)
				.map(identity -> new ActorView(actorId, IdentityMode.ANONYMOUS, identity.getHandle(),
						identity.getHandle(), null));
	}

	/**
	 * System-only reverse lookup. See the class javadoc before calling this from
	 * anything a user can reach.
	 */
	@Transactional(readOnly = true)
	public Optional<UUID> ownerUserIdForSystem(UUID actorId) {
		if (actorId == null) {
			return Optional.empty();
		}
		if (userRepository.existsById(actorId)) {
			return Optional.of(actorId);
		}
		return anonymousIdentityRepository.findById(actorId).map(identity -> identity.getUser().getId());
	}

	/** True when the given actor id belongs to (or is) the given real account. */
	@Transactional(readOnly = true)
	public boolean isOwnedBy(UUID actorId, UUID userId) {
		return ownerUserIdForSystem(actorId).map(userId::equals).orElse(false);
	}
}
