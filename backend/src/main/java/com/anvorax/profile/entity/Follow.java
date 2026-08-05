package com.anvorax.profile.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A directed edge in the social graph.
 *
 * <p>Follows are always between real accounts. Anonymous identities cannot
 * follow or be followed — a persistent social graph attached to a pseudonym
 * would let observers correlate it back to a real person over time.
 */
@Entity
@Table(name = "follows",
		uniqueConstraints = @UniqueConstraint(name = "uk_follow", columnNames = {"follower_id", "following_id"}),
		indexes = {
				@Index(name = "idx_follow_follower", columnList = "follower_id"),
				@Index(name = "idx_follow_following", columnList = "following_id")
		})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Follow extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "follower_id", nullable = false)
	private User follower;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "following_id", nullable = false)
	private User following;

	/** A subscription is a follow that also opts into upload notifications. */
	@Column(nullable = false)
	@Builder.Default
	private boolean subscribed = false;

	/**
	 * Set by the <em>followed</em> account, not the follower: "I count this person
	 * as a close friend." Stored on the existing edge rather than in a separate
	 * list because close friends are by definition a subset of followers, and a
	 * second table would let the two drift apart when someone unfollows.
	 */
	@Column(name = "close_friend", nullable = false)
	@Builder.Default
	private boolean closeFriend = false;
}
