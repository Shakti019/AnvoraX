package com.anvorax.video.dto;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * @param positionSeconds where the player currently is
 * @param watchedSeconds seconds actually watched since the last report, used for watch-time analytics
 */
public record WatchProgressRequest(@PositiveOrZero int positionSeconds, @PositiveOrZero int durationSeconds,
		@PositiveOrZero int watchedSeconds) {
}
