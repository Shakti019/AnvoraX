package com.anvorax.post.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.Size;

public record UpdatePostRequest(@Size(max = 150) String title, @Size(max = 5000) String text,
		Visibility visibility, Boolean pinned) {
}
