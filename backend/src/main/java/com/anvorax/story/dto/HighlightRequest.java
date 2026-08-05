package com.anvorax.story.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HighlightRequest(@NotBlank @Size(max = 60) String title, String coverKey) {
}
