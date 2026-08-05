package com.anvorax.story.dto;

import com.anvorax.common.dto.AuthorView;

import java.time.Instant;
import java.util.List;

/**
 * One author's frames grouped into a single tappable ring in the story bar.
 *
 * @param allSeen drives the ring colour — an unseen reel is shown highlighted
 */
public record StoryReelResponse(AuthorView author, List<StoryResponse> stories, boolean allSeen,
		Instant latestAt) {
}
