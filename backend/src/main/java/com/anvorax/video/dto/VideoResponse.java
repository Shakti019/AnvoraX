package com.anvorax.video.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.Visibility;
import com.anvorax.video.entity.VideoStatus;

import java.time.Instant;
import java.util.List;

public record VideoResponse(
		String id,
		AuthorView author,
		String title,
		String description,
		String videoUrl,
		String thumbnailUrl,
		int duration,
		String category,
		List<String> tags,
		VideoStatus status,
		Visibility visibility,
		boolean membersOnly,
		boolean commentsEnabled,
		long viewCount,
		long likeCount,
		long dislikeCount,
		long commentCount,
		long bookmarkCount,
		boolean flagged,
		Instant createdAt,
		boolean liked,
		boolean disliked,
		boolean bookmarked,
		boolean own,
		/** Resume position in seconds for the calling viewer, when they have one. */
		Integer resumeAt) {
}
