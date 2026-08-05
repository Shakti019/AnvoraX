package com.anvorax.analytics.model;

import java.time.Instant;
import java.util.List;

public final class AnalyticsModels {

	private AnalyticsModels() {
	}

	public record Counter(String label, long value) {
	}

	public record CreatorAnalyticsResponse(String handle, long posts, long videos, long shorts, long stories,
			long comments, long followers, long following, long communities, List<Counter> topSignals) {
	}

	public record PlatformAnalyticsResponse(long users, long communities, long channels, long posts, long videos,
			long shorts, long stories, long comments, long pendingReports, Instant generatedAt) {
	}
}