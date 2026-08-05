package com.anvorax.notification.repository;

import com.anvorax.common.model.ContentType;
import com.anvorax.notification.entity.Notification;
import com.anvorax.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

	Page<Notification> findByRecipientUserIdOrderByCreatedAtDesc(UUID recipientUserId, Pageable pageable);

	Page<Notification> findByRecipientUserIdAndReadAtIsNullOrderByCreatedAtDesc(UUID recipientUserId,
			Pageable pageable);

	Page<Notification> findByRecipientUserIdAndTypeOrderByCreatedAtDesc(UUID recipientUserId, NotificationType type,
			Pageable pageable);

	long countByRecipientUserIdAndReadAtIsNull(UUID recipientUserId);

	Optional<Notification> findByIdAndRecipientUserId(UUID id, UUID recipientUserId);

	/**
	 * Finds a recent notification of the same kind about the same content so
	 * repeated events collapse into one row instead of flooding the inbox.
	 */
	@Query("""
			select n from Notification n
			where n.recipientUserId = :recipientId and n.type = :type and n.contentId = :contentId
			  and n.readAt is null and n.createdAt > :since
			order by n.createdAt desc
			limit 1
			""")
	Optional<Notification> findGroupable(@Param("recipientId") UUID recipientId,
			@Param("type") NotificationType type, @Param("contentId") String contentId,
			@Param("since") Instant since);

	@Modifying
	@Query("update Notification n set n.readAt = :now where n.recipientUserId = :recipientId and n.readAt is null")
	int markAllRead(@Param("recipientId") UUID recipientId, @Param("now") Instant now);

	@Modifying
	@Query("delete from Notification n where n.recipientUserId = :recipientId")
	int deleteAllForRecipient(@Param("recipientId") UUID recipientId);

	@Modifying
	@Query("delete from Notification n where n.contentType = :contentType and n.contentId = :contentId")
	int deleteForContent(@Param("contentType") ContentType contentType, @Param("contentId") String contentId);

	@Modifying
	@Query("delete from Notification n where n.createdAt < :cutoff")
	int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
