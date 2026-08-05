package com.anvorax.video.dto;

import com.anvorax.common.model.ContentType;

import java.time.Instant;

public record WatchHistoryResponse(ContentType contentType, String contentId, int positionSeconds,
		int durationSeconds, boolean completed, Instant lastWatchedAt, VideoResponse video) {
}
