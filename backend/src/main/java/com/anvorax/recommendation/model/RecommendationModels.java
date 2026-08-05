package com.anvorax.recommendation.model;

import java.time.Instant;

public final class RecommendationModels {

	private RecommendationModels() {
	}

	public record FeedItem(String type, String id, String title, String snippet, String authorHandle,
			Instant createdAt, double score, String reason) {
	}

	public record FeedResponse(String surface, java.util.List<FeedItem> items) {
	}
}