package com.anvorax.video.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.common.model.ContentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Resume points and watch history, keyed to the real account.
 *
 * <p>Watch history is private and never rendered to anyone else, so tying it to
 * the account rather than the acting identity is safe — and it means a user who
 * switches to anonymous mode does not lose their place in a video.
 */
@Entity
@Table(name = "watch_history",
		uniqueConstraints = @UniqueConstraint(name = "uk_watch_history",
				columnNames = {"user_id", "content_type", "content_id"}),
		indexes = @Index(name = "idx_watch_history_user", columnList = "user_id,last_watched_at"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WatchHistory extends BaseEntity {

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "content_type", nullable = false, length = 20)
	private ContentType contentType;

	@Column(name = "content_id", nullable = false, length = 64)
	private String contentId;

	@Column(name = "position_seconds", nullable = false)
	@Builder.Default
	private int positionSeconds = 0;

	@Column(name = "duration_seconds", nullable = false)
	@Builder.Default
	private int durationSeconds = 0;

	@Column(name = "watch_count", nullable = false)
	@Builder.Default
	private int watchCount = 1;

	@Column(name = "completed", nullable = false)
	@Builder.Default
	private boolean completed = false;

	@Column(name = "last_watched_at", nullable = false)
	@Builder.Default
	private Instant lastWatchedAt = Instant.now();
}
