package com.anvorax.video.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateVideoRequest(
		@Size(max = 150) String title,
		@Size(max = 5000) String description,
		String thumbnailKey,
		@Size(max = 60) String category,
		List<String> tags,
		Visibility visibility,
		Boolean membersOnly,
		Boolean commentsEnabled) {
}
