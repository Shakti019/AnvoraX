package com.anvorax.story.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.model.Visibility;

import java.time.Instant;

public record StoryResponse(
		String id,
		AuthorView author,
		String caption,
		MediaItem media,
		String linkUrl,
		String linkLabel,
		String backgroundColor,
		Visibility visibility,
		boolean closeFriendsOnly,
		boolean allowReplies,
		Instant createdAt,
		Instant expiresAt,
		String highlightId,
		long viewCount,
		long likeCount,
		long replyCount,
		/** True when the caller has already watched this frame. */
		boolean seen,
		boolean liked,
		boolean own) {
}
