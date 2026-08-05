package com.anvorax.video.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateVideoRequest(
		@NotBlank(message = "A video needs a title") @Size(max = 150) String title,
		@Size(max = 5000) String description,
		@NotBlank(message = "Upload the video file first, then pass its storage key") String videoKey,
		String thumbnailKey,
		@PositiveOrZero int duration,
		Long sizeBytes,
		@Size(max = 60) String category,
		List<String> tags,
		Visibility visibility,
		Boolean membersOnly,
		Boolean commentsEnabled) {
}
