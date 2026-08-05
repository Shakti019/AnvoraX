package com.anvorax.celebrity.service;

import com.anvorax.celebrity.entity.EngagementSignal;
import com.anvorax.celebrity.entity.SignalType;
import com.anvorax.celebrity.repository.EngagementSignalRepository;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.model.ContentType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Turns domain events into scoreable signals.
 *
 * <p>Same contract as the notification listener: async, its own transaction, and
 * it swallows its own failures. Nobody's like should fail because the
 * leaderboard had a bad day.
 *
 * <p>Self-signals are dropped. Liking your own post, or viewing it while
 * editing, is not applause, and letting it count would make the crown a measure
 * of how often someone refreshes their own page.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CelebritySignalListener {

	private final EngagementSignalRepository signalRepository;

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onReaction(DomainEvents.ContentReacted event) {
		// Only likes reach this event today, but check anyway so a future dislike
		// event cannot quietly start earning someone the crown.
		if (!"LIKE".equalsIgnoreCase(event.reaction())) {
			return;
		}
		record(event.ownerActorId(), event.actorId(), SignalType.LIKE, event.contentType(), event.contentId());
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onComment(DomainEvents.CommentCreated event) {
		record(event.ownerActorId(), event.actorId(), SignalType.COMMENT, event.targetType(), event.targetId());
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onView(DomainEvents.ContentViewed event) {
		record(event.ownerActorId(), event.viewerActorId(), SignalType.VIEW, event.contentType(), event.contentId());
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onFollow(DomainEvents.FollowCreated event) {
		// A follow is attached to the person, not to a piece of content, so it has
		// no contentId — the scorer treats those as "profile-level" signals.
		record(event.targetUserId(), event.followerUserId(),
				event.subscribed() ? SignalType.SUBSCRIBE : SignalType.FOLLOW, ContentType.USER, null);
	}

	private void record(UUID ownerActorId, UUID sourceActorId, SignalType signal, ContentType contentType,
			String contentId) {
		if (ownerActorId == null || ownerActorId.equals(sourceActorId)) {
			return;
		}
		try {
			signalRepository.save(EngagementSignal.builder()
					.ownerActorId(ownerActorId)
					.sourceActorId(sourceActorId)
					.signal(signal)
					.contentType(contentType)
					.contentId(contentId)
					.occurredAt(Instant.now())
					.build());
		} catch (RuntimeException ex) {
			log.warn("Could not record {} signal for {}: {}", signal, ownerActorId, ex.toString());
		}
	}
}
