package com.anvorax.notification.entity;

import com.anvorax.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Per-user delivery switches.
 *
 * <p>Defaults are all-on except the noisiest channel (reactions on your own
 * content), because a brand-new account with everything muted looks broken.
 */
@Entity
@Table(name = "notification_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPreference extends BaseEntity {

	@Column(name = "user_id", nullable = false, unique = true)
	private UUID userId;

	@Column(nullable = false)
	@Builder.Default
	private boolean followers = true;

	@Column(nullable = false)
	@Builder.Default
	private boolean uploads = true;

	@Column(nullable = false)
	@Builder.Default
	private boolean reactions = true;

	@Column(nullable = false)
	@Builder.Default
	private boolean comments = true;

	@Column(nullable = false)
	@Builder.Default
	private boolean mentions = true;

	@Column(name = "chat_messages", nullable = false)
	@Builder.Default
	private boolean chatMessages = true;

	@Column(name = "email_digest", nullable = false)
	@Builder.Default
	private boolean emailDigest = false;
}
