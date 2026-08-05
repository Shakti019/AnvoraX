package com.anvorax.video.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlaylistRequest(@NotBlank @Size(max = 120) String title, @Size(max = 1000) String description,
		String thumbnailKey, Visibility visibility) {
}
