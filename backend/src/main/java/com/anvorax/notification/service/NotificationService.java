package com.anvorax.notification.service;

import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.model.ContentType;
import com.anvorax.notification.dto.NotificationPreferenceRequest;
import com.anvorax.notification.dto.NotificationPreferenceResponse;
import com.anvorax.notification.dto.NotificationResponse;
import com.anvorax.notification.entity.Notification;
import com.anvorax.notification.entity.NotificationPreference;
import com.anvorax.notification.entity.NotificationType;
import com.anvorax.notification.repository.NotificationPreferenceRepository;
import com.anvorax.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Writes and reads the inbox.
 *
 * <p>Deliberately knows nothing about <em>why</em> a notification exists — the
 * event listener translates domain events into calls here. That split is what
 * lets a new content type start notifying without touching this class.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

	/** Repeated events inside this window collapse onto one row. */
	private static final long GROUPING_WINDOW_HOURS = 12;

	/** Fan-out cap: past this, a batch is truncated rather than blocking the request. */
	private static final int MAX_FANOUT = 5000;

	private final NotificationRepository notificationRepository;
	private final NotificationPreferenceRepository preferenceRepository;

	/**
	 * @param recipientUserId the real account; an inbox must survive identity switches
	 */
	@Transactional
	public void notify(UUID recipientUserId, NotificationType type, UUID actorId, String actorHandle,
			boolean actorAnonymous, ContentType contentType, String contentId, String message, String targetUrl) {
		if (recipientUserId == null) {
			return;
		}
		// Never notify someone about their own action, in either identity.
		if (recipientUserId.equals(actorId)) {
			return;
		}
		if (!isEnabled(recipientUserId, type)) {
			return;
		}
		if (contentId != null) {
			Instant since = Instant.now().minus(GROUPING_WINDOW_HOURS, ChronoUnit.HOURS);
			var groupable = notificationRepository.findGroupable(recipientUserId, type, contentId, since);
			if (groupable.isPresent()) {
				Notification existing = groupable.get();
				existing.setGroupCount(existing.getGroupCount() + 1);
				existing.setActorId(actorId);
				existing.setActorHandle(actorHandle);
				existing.setActorAnonymous(actorAnonymous);
				existing.setMessage(message);
				notificationRepository.save(existing);
				return;
			}
		}
		notificationRepository.save(Notification.builder()
				.recipientUserId(recipientUserId)
				.type(type)
				.actorId(actorId)
				.actorHandle(actorHandle)
				.actorAnonymous(actorAnonymous)
				.contentType(contentType)
				.contentId(contentId)
				.message(message)
				.targetUrl(targetUrl)
				.build());
	}

	/**
	 * Fan-out for one-to-many events such as an upload reaching every subscriber.
	 * Written as a batch insert rather than N calls to {@link #notify} because a
	 * popular creator's upload would otherwise be thousands of round trips.
	 */
	@Transactional
	public int notifyMany(Collection<UUID> recipientUserIds, NotificationType type, UUID actorId, String actorHandle,
			boolean actorAnonymous, ContentType contentType, String contentId, String message, String targetUrl) {
		if (recipientUserIds == null || recipientUserIds.isEmpty()) {
			return 0;
		}
		List<Notification> batch = recipientUserIds.stream()
				.filter(java.util.Objects::nonNull)
				.distinct()
				.filter(recipient -> !recipient.equals(actorId))
				.filter(recipient -> isEnabled(recipient, type))
				.limit(MAX_FANOUT)
				.map(recipient -> Notification.builder()
						.recipientUserId(recipient)
						.type(type)
						.actorId(actorId)
						.actorHandle(actorHandle)
						.actorAnonymous(actorAnonymous)
						.contentType(contentType)
						.contentId(contentId)
						.message(message)
						.targetUrl(targetUrl)
						.build())
				.toList();
		notificationRepository.saveAll(batch);
		return batch.size();
	}

	@Transactional(readOnly = true)
	public PageResponse<NotificationResponse> inbox(UUID userId, boolean unreadOnly, NotificationType type,
			Pageable pageable) {
		var page = type != null
				? notificationRepository.findByRecipientUserIdAndTypeOrderByCreatedAtDesc(userId, type, pageable)
				: unreadOnly
						? notificationRepository.findByRecipientUserIdAndReadAtIsNullOrderByCreatedAtDesc(userId,
								pageable)
						: notificationRepository.findByRecipientUserIdOrderByCreatedAtDesc(userId, pageable);
		return PageResponse.from(page.map(this::toResponse));
	}

	@Transactional(readOnly = true)
	public long unreadCount(UUID userId) {
		return notificationRepository.countByRecipientUserIdAndReadAtIsNull(userId);
	}

	@Transactional
	public void markRead(UUID userId, UUID notificationId) {
		notificationRepository.findByIdAndRecipientUserId(notificationId, userId).ifPresent(notification -> {
			if (notification.getReadAt() == null) {
				notification.setReadAt(Instant.now());
				notificationRepository.save(notification);
			}
		});
	}

	@Transactional
	public int markAllRead(UUID userId) {
		return notificationRepository.markAllRead(userId, Instant.now());
	}

	@Transactional
	public void delete(UUID userId, UUID notificationId) {
		notificationRepository.findByIdAndRecipientUserId(notificationId, userId)
				.ifPresent(notificationRepository::delete);
	}

	@Transactional
	public int clear(UUID userId) {
		return notificationRepository.deleteAllForRecipient(userId);
	}

	/** Called when content disappears, so the inbox never links to a 404. */
	@Transactional
	public int purgeForContent(ContentType contentType, String contentId) {
		return notificationRepository.deleteForContent(contentType, contentId);
	}

	@Transactional(readOnly = true)
	public NotificationPreferenceResponse preferences(UUID userId) {
		return toResponse(loadPreference(userId));
	}

	@Transactional
	public NotificationPreferenceResponse updatePreferences(UUID userId, NotificationPreferenceRequest request) {
		NotificationPreference preference = preferenceRepository.findByUserId(userId)
				.orElseGet(() -> NotificationPreference.builder().userId(userId).build());
		if (request.followers() != null) {
			preference.setFollowers(request.followers());
		}
		if (request.uploads() != null) {
			preference.setUploads(request.uploads());
		}
		if (request.reactions() != null) {
			preference.setReactions(request.reactions());
		}
		if (request.comments() != null) {
			preference.setComments(request.comments());
		}
		if (request.mentions() != null) {
			preference.setMentions(request.mentions());
		}
		if (request.chatMessages() != null) {
			preference.setChatMessages(request.chatMessages());
		}
		if (request.emailDigest() != null) {
			preference.setEmailDigest(request.emailDigest());
		}
		return toResponse(preferenceRepository.save(preference));
	}

	private boolean isEnabled(UUID userId, NotificationType type) {
		NotificationPreference preference = loadPreference(userId);
		return switch (type) {
			case NEW_FOLLOWER, NEW_SUBSCRIBER -> preference.isFollowers();
			case CONTENT_PUBLISHED -> preference.isUploads();
			case REACTION -> preference.isReactions();
			case COMMENT, COMMENT_REPLY -> preference.isComments();
			case MENTION -> preference.isMentions();
			case CHAT_MESSAGE -> preference.isChatMessages();
			// Moderation and system messages are not optional — they carry consequences.
			case MODERATION_ACTION, SYSTEM, COMMUNITY_INVITE -> true;
		};
	}

	/** Absent row means defaults; not persisted on read so a lookup stays read-only. */
	private NotificationPreference loadPreference(UUID userId) {
		return preferenceRepository.findByUserId(userId)
				.orElseGet(() -> NotificationPreference.builder().userId(userId).build());
	}

	private NotificationResponse toResponse(Notification notification) {
		return new NotificationResponse(
				notification.getId(),
				notification.getType(),
				notification.getActorId() == null ? null : notification.getActorId().toString(),
				notification.getActorHandle(),
				notification.isActorAnonymous(),
				notification.getContentType(),
				notification.getContentId(),
				notification.getMessage(),
				notification.getTargetUrl(),
				notification.getGroupCount(),
				notification.isRead(),
				notification.getCreatedAt());
	}

	private NotificationPreferenceResponse toResponse(NotificationPreference preference) {
		return new NotificationPreferenceResponse(preference.isFollowers(), preference.isUploads(),
				preference.isReactions(), preference.isComments(), preference.isMentions(),
				preference.isChatMessages(), preference.isEmailDigest());
	}
}
