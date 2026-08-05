package com.anvorax.celebrity.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The dials that decide how the crown behaves. Every one of them is a product
 * judgement, so they live in configuration rather than scattered constants.
 *
 * @param windowHours     how far back the score looks — the "in 24 hours" rule
 * @param halfLifeHours   age at which a signal is worth half a fresh one, so
 *                        this morning's surge outranks yesterday's
 * @param minScore        floor below which nobody is crowned; on a quiet
 *                        platform an empty spotlight beats a fake one
 * @param takeoverMargin  how far a challenger must clear the incumbent to take
 *                        over. Above 1.0 this is hysteresis: without it the
 *                        crown would flip back and forth every refresh whenever
 *                        two creators sit within a like of each other
 * @param boardSize       how many creators the public leaderboard exposes
 * @param refreshMillis   scheduled recompute interval
 * @param retentionHours  how long signal rows are kept before purging
 * @param maxSignals      hard cap on rows read per pass
 */
@ConfigurationProperties(prefix = "anvorax.celebrity")
public record CelebrityProperties(
		Integer windowHours,
		Double halfLifeHours,
		Double minScore,
		Double takeoverMargin,
		Integer boardSize,
		Long refreshMillis,
		Integer retentionHours,
		Integer maxSignals) {

	public CelebrityProperties {
		windowHours = windowHours == null ? 24 : Math.max(1, windowHours);
		halfLifeHours = halfLifeHours == null ? 12.0 : Math.max(0.5, halfLifeHours);
		minScore = minScore == null ? 20.0 : Math.max(0.0, minScore);
		takeoverMargin = takeoverMargin == null ? 1.10 : Math.max(1.0, takeoverMargin);
		boardSize = boardSize == null ? 10 : Math.min(50, Math.max(3, boardSize));
		refreshMillis = refreshMillis == null ? 120_000L : Math.max(10_000L, refreshMillis);
		retentionHours = retentionHours == null ? 48 : Math.max(windowHours, retentionHours);
		maxSignals = maxSignals == null ? 50_000 : Math.max(1_000, maxSignals);
	}
}
