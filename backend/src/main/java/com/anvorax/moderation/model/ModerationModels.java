package com.anvorax.moderation.model;

import com.anvorax.common.model.ContentType;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.UUID;

public final class ModerationModels {

	private ModerationModels() {
	}

	public enum ReportStatus {
		OPEN,
		REVIEWING,
		RESOLVED,
		DISMISSED
	}

	public enum ReportDecision {
		REMOVE,
		WARN,
		DISMISS,
		ESCALATE
	}

	public record CreateReportRequest(ContentType targetType, String targetId, @NotBlank String reason,
			String details) {
	}

	public record ResolveReportRequest(ReportDecision decision, String note) {
	}

	public record DeAnonymizeRequest(UUID anonymousActorId, @NotBlank String reason) {
	}

	public record ReportResponse(UUID id, ContentType targetType, String targetId, UUID reporterUserId, String reason,
			String details, ReportStatus status, UUID moderatorUserId, ReportDecision decision, String note,
			Instant createdAt, Instant updatedAt) {
	}

	public record ReviewQueueEntry(UUID id, ContentType targetType, String targetId, String reason, String details,
			ReportStatus status, Instant createdAt) {
	}

	public record DeAnonymizeResponse(UUID anonymousActorId, UUID resolvedUserId, String handle, String reason) {
	}
}