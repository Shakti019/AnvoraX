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
 * One stretch of time during which a single creator held the platform crown.
 *
 * <p>Kept as history rather than a mutable "current celebrity" pointer: the
 * interesting question is usually "who held it, for how long, and who took it
 * from them", and that only survives if each handover writes a row.
 *
 * <p>Exactly one row has {@code reigning = true} at a time; ending a reign
 * stamps {@code endedAt} and clears the flag in the same transaction that opens
 * the next one.
 */
@Entity
@Table(name = "celebrity_reigns",
		indexes = {
				@Index(name = "idx_reign_reigning", columnList = "reigning"),
				@Index(name = "idx_reign_actor", columnList = "actor_id")
		})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CelebrityReign extends BaseEntity {

	@Column(name = "actor_id", nullable = false)
	private UUID actorId;

	@Column(nullable = false, length = 80)
	private String handle;

	@Column(name = "display_name", length = 120)
	private String displayName;

	@Column(name = "avatar_url", length = 512)
	private String avatarUrl;

	/** The score at the last refresh, so the badge shows live numbers, not stale ones. */
	@Column(nullable = false)
	private double score;

	/** What the closest challenger had at the same moment — the visible "lead". */
	@Column(name = "runner_up_score", nullable = false)
	@Builder.Default
	private double runnerUpScore = 0;

	@Column(name = "peak_score", nullable = false)
	@Builder.Default
	private double peakScore = 0;

	@Column(name = "like_count", nullable = false)
	@Builder.Default
	private long likeCount = 0;

	@Column(name = "comment_count", nullable = false)
	@Builder.Default
	private long commentCount = 0;

	@Column(name = "view_count", nullable = false)
	@Builder.Default
	private long viewCount = 0;

	@Column(name = "follower_count", nullable = false)
	@Builder.Default
	private long followerCount = 0;

	/** Distinct people behind the signals — breadth, not volume. */
	@Column(name = "supporter_count", nullable = false)
	@Builder.Default
	private long supporterCount = 0;

	@Enumerated(EnumType.STRING)
	@Column(name = "top_content_type", length = 20)
	private ContentType topContentType;

	@Column(name = "top_content_id", length = 64)
	private String topContentId;

	@Column(name = "top_content_title", length = 300)
	private String topContentTitle;

	/** Human-readable justification, rendered verbatim in the trending spotlight. */
	@Column(nullable = false, length = 400)
	private String reason;

	@Column(name = "started_at", nullable = false)
	private Instant startedAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	@Column(nullable = false)
	@Builder.Default
	private boolean reigning = true;

	/** Who was dethroned, for the "took the crown from @x" line. */
	@Column(name = "previous_actor_id")
	private UUID previousActorId;

	@Column(name = "previous_handle", length = 80)
	private String previousHandle;
}
