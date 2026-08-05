package com.anvorax.profile.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The public creator page: banner, links, and denormalised counters.
 *
 * <p>Counters are maintained incrementally rather than counted on read — a
 * {@code SELECT count(*)} over the follow table on every profile view would not
 * survive a popular creator.
 */
@Entity
@Table(name = "creator_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatorProfile extends BaseEntity {

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	@Column(name = "banner_url", length = 512)
	private String bannerUrl;

	@Column(length = 100)
	private String location;

	@Column(name = "website_url", length = 512)
	private String websiteUrl;

	@Column(length = 200)
	private String tagline;

	@Column(name = "follower_count", nullable = false)
	@Builder.Default
	private long followerCount = 0;

	@Column(name = "following_count", nullable = false)
	@Builder.Default
	private long followingCount = 0;

	@Column(name = "subscriber_count", nullable = false)
	@Builder.Default
	private long subscriberCount = 0;

	@Column(name = "content_count", nullable = false)
	@Builder.Default
	private long contentCount = 0;

	@Column(name = "total_views", nullable = false)
	@Builder.Default
	private long totalViews = 0;
}
