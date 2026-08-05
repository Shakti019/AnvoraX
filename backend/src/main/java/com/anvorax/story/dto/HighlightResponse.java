package com.anvorax.story.dto;

import com.anvorax.common.dto.AuthorView;

import java.time.Instant;
import java.util.List;

public record HighlightResponse(String id, AuthorView author, String title, String coverUrl, int storyCount,
		List<StoryResponse> stories, Instant createdAt, boolean own) {
}
