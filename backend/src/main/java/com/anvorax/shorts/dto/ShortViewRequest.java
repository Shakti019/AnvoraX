package com.anvorax.shorts.dto;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * @param watchedSeconds how long the viewer stayed on the clip
 * @param completed true when the clip played through to the end
 */
public record ShortViewRequest(@PositiveOrZero int watchedSeconds, boolean completed) {
}
