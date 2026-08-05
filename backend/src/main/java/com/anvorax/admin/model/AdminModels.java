package com.anvorax.admin.model;

import com.anvorax.analytics.model.AnalyticsModels.PlatformAnalyticsResponse;
import com.anvorax.moderation.model.ModerationModels.ReportResponse;

import java.util.List;

public final class AdminModels {

	private AdminModels() {
	}

	public record AdminDashboardResponse(PlatformAnalyticsResponse platform, long openReports, long users,
			List<ReportResponse> recentReports) {
	}

	public record UserSummary(String id, String username, String email, String status, String roleCount) {
	}
}