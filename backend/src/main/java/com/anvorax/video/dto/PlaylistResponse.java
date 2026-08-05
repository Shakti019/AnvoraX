package com.anvorax.video.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.Visibility;

import java.time.Instant;
import java.util.List;

public record PlaylistResponse(
		String id,
		AuthorView author,
		String title,
		String description,
		String thumbnailUrl,
		Visibility visibility,
		int videoCount,
		List<VideoResponse> videos,
		Instant createdAt,
		boolean own) {
}
