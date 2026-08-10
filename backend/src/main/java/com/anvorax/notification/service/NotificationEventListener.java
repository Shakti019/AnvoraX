package com.anvorax.notification.service;

import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.model.ContentType;
import com.anvorax.identity.service.ActorResolver;
import com.anvorax.notification.entity.NotificationType;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * The only consumer of {@link DomainEvents}.
 *
 * <p>Everything here runs {@code @Async} in a {@code REQUIRES_NEW} transaction:
 * a like should not get slower because the author has 40,000 subscribers, and a
 * failure to deliver a notification must never roll back the like itself. That
 * is also why every handler swallows its own exceptions.
 *
 * <p>Resolving an anonymous actor to a real inbox goes through
 * {@link ActorResolver#ownerUserIdForSystem} — machine-only, unaudited, and the
 * resolved id never reaches a response body. What the recipient sees is the
 * anonymous handle carried on the event.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

	private final NotificationService notificationService;
	private final ActorResolver actorResolver;
	private final FollowRepository followRepository;
	private final UserRepository userRepository;

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onFollow(DomainEvents.FollowCreated event) {
		safely(() -> notificationService.notify(
				event.targetUserId(),
				event.subscribed() ? NotificationType.NEW_SUBSCRIBER : NotificationType.NEW_FOLLOWER,
				event.followerUserId(),
				event.followerHandle(),
				false,
				ContentType.USER,
				event.followerUserId().toString(),
				event.followerHandle() + (event.subscribed() ? " subscribed to you" : " started following you"),
				"/profiles/" + event.followerHandle()));
	}

	/**
	 * Upload fan-out. Only subscribers are notified, not every follower — a follow
	 * is interest, a subscription is consent to be interrupted.
	 */
	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onContentPublished(DomainEvents.ContentPublished event) {
		safely(() -> {
			// Anonymous posts are not announced: pushing them to a subscriber list would
			// tie the pseudonym to the account's audience.
			if (event.anonymous()) {
				return;
			}
			if (!userRepository.existsById(event.authorActorId())) {
				return;
			}
			List<UUID> subscribers = followRepository.findSubscriberIds(event.authorActorId());
			if (subscribers.isEmpty()) {
				return;
			}
			int delivered = notificationService.notifyMany(subscribers, NotificationType.CONTENT_PUBLISHED,
					event.authorActorId(), event.authorHandle(), false, event.contentType(), event.contentId(),
					event.authorHandle() + " posted " + article(event.contentType()) + label(event.contentType())
							+ (event.title() == null || event.title().isBlank() ? "" : ": " + event.title()),
					deepLink(event.contentType(), event.contentId()));
			log.debug("Fanned out {} upload notifications for {}", delivered, event.contentId());
		});
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onReaction(DomainEvents.ContentReacted event) {
		safely(() -> actorResolver.ownerUserIdForSystem(event.ownerActorId()).ifPresent(recipient ->
				notificationService.notify(recipient, NotificationType.REACTION, event.actorId(),
						event.actorHandle(), isAnonymous(event.actorId()), event.contentType(), event.contentId(),
						event.actorHandle() + " liked your " + label(event.contentType()),
						deepLink(event.contentType(), event.contentId()))));
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onComment(DomainEvents.CommentCreated event) {
		safely(() -> actorResolver.ownerUserIdForSystem(event.ownerActorId()).ifPresent(recipient -> {
			boolean isReply = event.targetType() == ContentType.COMMENT;
			notificationService.notify(recipient,
					isReply ? NotificationType.COMMENT_REPLY : NotificationType.COMMENT,
					event.actorId(), event.actorHandle(), isAnonymous(event.actorId()),
					event.targetType(), event.commentId(),
					event.actorHandle() + (isReply ? " replied: " : " commented: ") + event.excerpt(),
					deepLink(event.targetType(), event.targetId()));
		}));
	}

	@Async
	@EventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void onMention(DomainEvents.UsersMentioned event) {
		safely(() -> {
			if (event.usernames() == null || event.usernames().isEmpty()) {
				return;
			}
			List<UUID> recipients = event.usernames().stream()
					.map(userRepository::findByUsernameIgnoreCase)
					.flatMap(java.util.Optional::stream)
					.map(user -> user.getId())
					.toList();
			notificationService.notifyMany(recipients, NotificationType.MENTION, event.actorId(),
					event.actorHandle(), isAnonymous(event.actorId()), event.contentType(), event.contentId(),
					event.actorHandle() + " mentioned you",
					deepLink(event.contentType(), event.contentId()));
		});
	}

	private boolean isAnonymous(UUID actorId) {
		return actorId != null && !userRepository.existsById(actorId);
	}

	static String deepLink(ContentType type, String id) {
		return switch (type) {
			case VIDEO -> "/videos/" + id;
			case SHORT -> "/shorts/" + id;
			case POST -> "/posts/" + id;
			case STORY -> "/stories/" + id;
			case COMMENT -> "/comments/" + id;
			case CHAT_MESSAGE -> "/chat/" + id;
			case USER -> "/profiles/" + id;
		};
	}

	private static String label(ContentType type) {
		return switch (type) {
			case VIDEO -> "video";
			case SHORT -> "short";
			case POST -> "post";
			case STORY -> "story";
			case COMMENT -> "comment";
			case CHAT_MESSAGE -> "message";
			case USER -> "profile";
		};
	}

	private static String article(ContentType type) {
		return type == ContentType.SHORT ? "an " : "a ";
	}

	private void safely(Runnable action) {
		try {
			action.run();
		} catch (RuntimeException ex) {
			// A failed notification must never surface as a failed user action, but a
			// silently undelivered inbox is a bug — so it is logged with its stack.
			log.warn("Notification delivery failed", ex);
		}
	}
}
