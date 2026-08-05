package com.anvorax.shorts.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.Size;

public record UpdateShortRequest(
		@Size(max = 300) String caption,
		String thumbnailKey,
		Visibility visibility,
		Boolean allowRemix,
		Boolean commentsEnabled) {
}
