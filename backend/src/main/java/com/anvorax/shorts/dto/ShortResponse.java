package com.anvorax.shorts.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.Visibility;

import java.time.Instant;
import java.util.List;

public record ShortResponse(
		String id,
		AuthorView author,
		String caption,
		String videoUrl,
		String thumbnailUrl,
		int duration,
		List<String> hashtags,
		List<String> mentions,
		String soundId,
		String soundName,
		String remixOfId,
		long remixCount,
		Visibility visibility,
		boolean allowRemix,
		boolean commentsEnabled,
		long viewCount,
		long likeCount,
		long dislikeCount,
		long commentCount,
		long bookmarkCount,
		long shareCount,
		boolean flagged,
		Instant createdAt,
		boolean liked,
		boolean disliked,
		boolean bookmarked,
		boolean own) {
}
