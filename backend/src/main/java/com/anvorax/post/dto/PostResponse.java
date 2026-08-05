package com.anvorax.post.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.model.Visibility;

import java.time.Instant;
import java.util.List;

public record PostResponse(
		String id,
		AuthorView author,
		PostType type,
		String title,
		String text,
		List<MediaItem> media,
		List<String> hashtags,
		List<String> mentions,
		Visibility visibility,
		String communityId,
		String channelId,
		String replyToId,
		String rootId,
		PostResponse repostOf,
		long likeCount,
		long dislikeCount,
		long commentCount,
		long replyCount,
		long repostCount,
		long viewCount,
		long bookmarkCount,
		boolean edited,
		boolean pinned,
		boolean flagged,
		Instant createdAt,
		Instant updatedAt,
		boolean liked,
		boolean disliked,
		boolean bookmarked,
		boolean own) {
}
