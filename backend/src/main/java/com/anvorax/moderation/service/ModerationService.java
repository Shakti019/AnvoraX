package com.anvorax.moderation.service;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.ContentType;
import com.anvorax.common.service.AuditService;
import com.anvorax.identity.service.AnonymousIdentityService;
import com.anvorax.identity.service.ActorResolver;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.moderation.entity.ContentReport;
import com.anvorax.moderation.model.ModerationModels.CreateReportRequest;
import com.anvorax.moderation.model.ModerationModels.DeAnonymizeRequest;
import com.anvorax.moderation.model.ModerationModels.DeAnonymizeResponse;
import com.anvorax.moderation.model.ModerationModels.ReportDecision;
import com.anvorax.moderation.model.ModerationModels.ReportResponse;
import com.anvorax.moderation.model.ModerationModels.ReportStatus;
import com.anvorax.moderation.model.ModerationModels.ResolveReportRequest;
import com.anvorax.moderation.model.ModerationModels.ReviewQueueEntry;
import com.anvorax.moderation.repository.ContentReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ModerationService {

	private final ContentReportRepository reportRepository;
	private final AnonymousIdentityService anonymousIdentityService;
	private final ActorResolver actorResolver;
	private final AuditService auditService;

	@Transactional
	public ReportResponse report(IdentityContext viewer, CreateReportRequest request) {
		if (request.targetType() == null || request.targetId() == null || request.targetId().isBlank()) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_REPORT", "Target type and target id are required");
		}
		ContentReport report = ContentReport.builder()
				.targetType(request.targetType())
				.targetId(request.targetId())
				.reporterUserId(viewer.userId())
				.reason(request.reason())
				.details(request.details())
				.status(ReportStatus.OPEN)
				.build();
		ContentReport saved = reportRepository.save(report);
		auditService.record(viewer.userId(), "CONTENT_REPORTED", request.targetType().name(), request.targetId(), request.reason());
		return toResponse(saved);
	}

	@Transactional(readOnly = true)
	public Page<ReviewQueueEntry> queue(Pageable pageable) {
		return reportRepository.findByStatusOrderByCreatedAtAsc(ReportStatus.OPEN, pageable).map(this::toQueueEntry);
	}

	@Transactional
	public ReportResponse resolve(IdentityContext viewer, UUID reportId, ResolveReportRequest request) {
		ContentReport report = reportRepository.findById(reportId)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "REPORT_NOT_FOUND", "Report not found"));
		report.setStatus(request.decision() == ReportDecision.DISMISS ? ReportStatus.DISMISSED : ReportStatus.RESOLVED);
		report.setModeratorUserId(viewer.userId());
		report.setDecision(request.decision());
		report.setNote(request.note());
		ContentReport saved = reportRepository.save(report);
		auditService.record(viewer.userId(), "CONTENT_REPORT_RESOLVED", report.getTargetType().name(), report.getTargetId(), request.note());
		return toResponse(saved);
	}

	@Transactional(readOnly = true)
	public DeAnonymizeResponse deanonymize(IdentityContext viewer, DeAnonymizeRequest request) {
		UUID resolvedUserId = anonymousIdentityService.resolveToUserId(request.anonymousActorId(), viewer.userId(), request.reason());
		String handle = actorResolver.describe(request.anonymousActorId()).map(ActorResolver.ActorView::handle).orElse(null);
		return new DeAnonymizeResponse(request.anonymousActorId(), resolvedUserId, handle, request.reason());
	}

	@Transactional(readOnly = true)
	public Page<ReportResponse> reportsByTarget(ContentType targetType, String targetId, Pageable pageable) {
		return reportRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc(targetType, targetId).stream()
				.map(this::toResponse)
				.collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), list -> {
					org.springframework.data.domain.PageImpl<ReportResponse> page = new org.springframework.data.domain.PageImpl<>(list, pageable, list.size());
					return page;
				}));
	}

	private ReviewQueueEntry toQueueEntry(ContentReport report) {
		return new ReviewQueueEntry(report.getId(), report.getTargetType(), report.getTargetId(), report.getReason(),
				report.getDetails(), report.getStatus(), report.getCreatedAt());
	}

	private ReportResponse toResponse(ContentReport report) {
		return new ReportResponse(report.getId(), report.getTargetType(), report.getTargetId(), report.getReporterUserId(),
				report.getReason(), report.getDetails(), report.getStatus(), report.getModeratorUserId(), report.getDecision(),
				report.getNote(), report.getCreatedAt(), report.getUpdatedAt());
	}
}