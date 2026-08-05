package com.anvorax.shorts.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateShortRequest(
		@Size(max = 300) String caption,
		@NotBlank(message = "Upload the clip first, then pass its storage key") String videoKey,
		String thumbnailKey,
		@PositiveOrZero int duration,
		Long sizeBytes,
		@Size(max = 120) String soundName,
		String soundId,
		String remixOfId,
		Visibility visibility,
		Boolean allowRemix,
		Boolean commentsEnabled) {
}
