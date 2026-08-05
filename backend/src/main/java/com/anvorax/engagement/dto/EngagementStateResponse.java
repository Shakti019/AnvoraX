package com.anvorax.engagement.dto;

import com.anvorax.common.model.ContentType;
import com.anvorax.engagement.entity.ReactionType;

/**
 * Everything a content card needs to render its action bar in one shot.
 */
public record EngagementStateResponse(ContentType contentType, String contentId, ReactionType myReaction,
		boolean bookmarked, long likeCount, long dislikeCount) {
}
