package com.anvorax.search.model;

import java.time.Instant;
import java.util.UUID;

public final class SearchModels {

	private SearchModels() {
	}

	public record SearchHit(String type, String id, String title, String snippet, String authorHandle,
			Instant createdAt, double score) {
	}

	public record SearchResponse(String query, java.util.List<SearchHit> hits, java.util.List<SearchHit> trending) {
	}

	public record SearchSummary(long totalHits, long trendingCount) {
	}
}