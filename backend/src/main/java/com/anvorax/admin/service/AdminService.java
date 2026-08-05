package com.anvorax.admin.service;

import com.anvorax.admin.model.AdminModels.AdminDashboardResponse;
import com.anvorax.analytics.service.AnalyticsService;
import com.anvorax.moderation.model.ModerationModels.ReportResponse;
import com.anvorax.moderation.repository.ContentReportRepository;
import com.anvorax.moderation.service.ModerationService;
import com.anvorax.user.entity.User;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {

	private final AnalyticsService analyticsService;
	private final ModerationService moderationService;
	private final ContentReportRepository reportRepository;
	private final UserRepository userRepository;

	public AdminDashboardResponse dashboard() {
		List<ReportResponse> reports = reportRepository.findByStatusOrderByCreatedAtAsc(
				com.anvorax.moderation.model.ModerationModels.ReportStatus.OPEN, PageRequest.of(0, 10)).stream()
				.map(report -> new ReportResponse(report.getId(), report.getTargetType(), report.getTargetId(), report.getReporterUserId(),
						report.getReason(), report.getDetails(), report.getStatus(), report.getModeratorUserId(), report.getDecision(),
						report.getNote(), report.getCreatedAt(), report.getUpdatedAt()))
				.toList();
		return new AdminDashboardResponse(analyticsService.platform(), reportRepository.countByStatus(com.anvorax.moderation.model.ModerationModels.ReportStatus.OPEN), userRepository.count(), reports);
	}

	public List<User> users() {
		return userRepository.findAll();
	}
}