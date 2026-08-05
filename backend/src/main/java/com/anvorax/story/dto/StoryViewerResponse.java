package com.anvorax.story.dto;

import java.time.Instant;

/** A single entry in the "who watched this" list. */
public record StoryViewerResponse(String actorId, String handle, boolean anonymous, Instant viewedAt,
		String reaction) {
}
