package com.anvorax.profile.dto;

import com.anvorax.celebrity.dto.CelebrityDtos.Badge;

import java.util.UUID;

/**
 * @param celebrity never null — {@link Badge#NONE} for the overwhelming majority
 *                  of profiles. Carrying it on the profile payload rather than
 *                  behind a second request is what lets the page render the
 *                  crowned theme on first paint instead of flashing the plain
 *                  one and then restyling.
 */
public record CreatorProfileResponse(UUID userId, String username, String displayName, String avatarUrl, String bio,
		String bannerUrl, String location, String websiteUrl, String tagline, long followerCount,
		long followingCount, long subscriberCount, long contentCount, long totalViews,
		boolean followedByViewer, boolean subscribedByViewer, Badge celebrity) {
}
