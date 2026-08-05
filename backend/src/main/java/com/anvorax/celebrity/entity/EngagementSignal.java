package com.anvorax.celebrity.entity;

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

import java.time.Instant;
import java.util.UUID;

/**
 * One appreciation event, attributed to the creator who received it.
 *
 * <p>{@code ownerActorId} is the load-bearing column — it is what makes "who was
 * most liked in the last 24 hours" a single indexed range scan instead of a
 * cross-store join.
 *
 * <p>{@code sourceActorId} is kept so breadth can be measured: 200 likes from
 * 200 people is a different story from 200 views by the same three, and the
 * score multiplies by distinct supporters to say so. It is an actor id, never a
 * user id, so an anonymous supporter stays anonymous here too.
 *
 * <p>Rows are disposable. Anything past the retention horizon is deleted on
 * every scheduled pass, so this table stays roughly proportional to two days of
 * traffic rather than growing forever.
 */
@Entity
@Table(name = "celebrity_signals",
		indexes = {
				@Index(name = "idx_signal_occurred", columnList = "occurred_at"),
				@Index(name = "idx_signal_owner_occurred", columnList = "owner_actor_id,occurred_at")
		})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EngagementSignal extends BaseEntity {

	/** The creator who earned this signal — a user id, or an anonymous identity id. */
	@Column(name = "owner_actor_id", nullable = false)
	private UUID ownerActorId;

	/** Who gave it. Null for signals with no identifiable giver. */
	@Column(name = "source_actor_id")
	private UUID sourceActorId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SignalType signal;

	@Enumerated(EnumType.STRING)
	@Column(name = "content_type", length = 20)
	private ContentType contentType;

	@Column(name = "content_id", length = 64)
	private String contentId;

	/**
	 * Set explicitly rather than leaning on {@code createdAt}: the scoring window
	 * is a product rule, and it should not silently change if auditing does.
	 */
	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;
}
