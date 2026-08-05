package com.anvorax.notification.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.common.model.ContentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * One entry in a user's inbox.
 *
 * <p>Stored in PostgreSQL, keyed to the <em>real</em> {@code recipientUserId}:
 * an inbox has to survive identity switching, and a user must see everything
 * addressed to either of their identities in one list. The actor who triggered
 * it, by contrast, is stored as a public actor id plus the handle captured at
 * the time — so a notification about an anonymous comment says "shadow_4821
 * replied" and holds nothing that could unmask them.
 */
@Entity
@Table(name = "notifications", indexes = {
		@Index(name = "idx_notification_inbox", columnList = "recipient_user_id, created_at"),
		@Index(name = "idx_notification_unread", columnList = "recipient_user_id, read_at"),
		@Index(name = "idx_notification_dedupe", columnList = "recipient_user_id, type, content_id, actor_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification extends BaseEntity {

	@Column(name = "recipient_user_id", nullable = false)
	private UUID recipientUserId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private NotificationType type;

	/** The public actor that caused this — never resolved back to an account for display. */
	@Column(name = "actor_id")
	private UUID actorId;

	@Column(name = "actor_handle", length = 60)
	private String actorHandle;

	@Column(name = "actor_anonymous", nullable = false)
	@Builder.Default
	private boolean actorAnonymous = false;

	@Enumerated(EnumType.STRING)
	@Column(name = "content_type", length = 24)
	private ContentType contentType;

	@Column(name = "content_id", length = 64)
	private String contentId;

	@Column(length = 300)
	private String message;

	/** Client-side deep link, e.g. {@code /videos/abc123}. */
	@Column(name = "target_url", length = 300)
	private String targetUrl;

	@Column(name = "read_at")
	private java.time.Instant readAt;

	/** Groups repeated events: "alice and 4 others liked your post". */
	@Column(name = "group_count", nullable = false)
	@Builder.Default
	private int groupCount = 1;

	public boolean isRead() {
		return readAt != null;
	}
}
