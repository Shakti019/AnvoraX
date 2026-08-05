package com.anvorax.common.event;

import com.anvorax.common.model.ContentType;

import java.util.List;
import java.util.UUID;

/**
 * The in-process event vocabulary that lets modules react to each other without
 * depending on each other.
 *
 * <p>Concretely: {@code profile} must not import {@code notification} (and vice
 * versa) or the two modules become a cycle. Publishing these records through
 * Spring's {@code ApplicationEventPublisher} keeps the dependency one-way —
 * producers know only this package. When the blueprint's Kafka phase lands,
 * these same records become the message payloads and only the transport
 * changes.
 *
 * <p>Every actor id below is a <em>public</em> actor id: a user id in public
 * mode, an anonymous identity id in anonymous mode. Consumers that need a real
 * account resolve it through {@code ActorResolver}.
 */
public final class DomainEvents {

	private DomainEvents() {
	}

	public record FollowCreated(UUID followerUserId, String followerHandle, UUID targetUserId, boolean subscribed) {
	}

	public record ContentPublished(UUID authorActorId, String authorHandle, ContentType contentType, String contentId,
			String title, boolean anonymous) {
	}

	public record ContentReacted(UUID actorId, String actorHandle, UUID ownerActorId, ContentType contentType,
			String contentId, String reaction) {
	}

	public record CommentCreated(UUID actorId, String actorHandle, UUID ownerActorId, ContentType targetType,
			String targetId, String commentId, String excerpt) {
	}

	public record UsersMentioned(UUID actorId, String actorHandle, List<String> usernames, ContentType contentType,
			String contentId) {
	}

	/** Emitted whenever content is viewed, so analytics and counters stay decoupled from playback. */
	public record ContentViewed(UUID ownerActorId, ContentType contentType, String contentId, UUID viewerActorId) {
	}
}
