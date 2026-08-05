package com.anvorax.moderation.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.model.ContentType;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.moderation.model.ModerationModels.CreateReportRequest;
import com.anvorax.moderation.model.ModerationModels.DeAnonymizeRequest;
import com.anvorax.moderation.model.ModerationModels.DeAnonymizeResponse;
import com.anvorax.moderation.model.ModerationModels.ReportResponse;
import com.anvorax.moderation.model.ModerationModels.ResolveReportRequest;
import com.anvorax.moderation.model.ModerationModels.ReviewQueueEntry;
import com.anvorax.moderation.service.ModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/moderation")
@RequiredArgsConstructor
@Tag(name = "Moderation", description = "Reports, review queue and de-anonymization")
public class ModerationController {

	private final ModerationService moderationService;
	private final IdentityContextResolver identity;

	@PostMapping("/reports")
	@Operation(summary = "File a report")
	public ResponseEntity<ApiResponse<ReportResponse>> report(@Valid @RequestBody CreateReportRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(moderationService.report(identity.require(), request), "Report created"));
	}

	@GetMapping("/review-queue")
	@Operation(summary = "Open reports awaiting review")
	public ResponseEntity<ApiResponse<Page<ReviewQueueEntry>>> queue(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(moderationService.queue(pageable(page, size))));
	}

	@PostMapping("/reports/{reportId}/resolve")
	@Operation(summary = "Resolve a report")
	public ResponseEntity<ApiResponse<ReportResponse>> resolve(@PathVariable UUID reportId,
			@Valid @RequestBody ResolveReportRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(moderationService.resolve(identity.require(), reportId, request), "Report resolved"));
	}

	@PostMapping("/de-anonymize")
	@Operation(summary = "Resolve an anonymous actor back to a real account")
	public ResponseEntity<ApiResponse<DeAnonymizeResponse>> deanonymize(@Valid @RequestBody DeAnonymizeRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(moderationService.deanonymize(identity.require(), request), "Resolved anonymous identity"));
	}

	@GetMapping("/reports/target")
	@Operation(summary = "Reports for a specific content item")
	public ResponseEntity<ApiResponse<Page<ReportResponse>>> reportsByTarget(@RequestParam ContentType targetType,
			@RequestParam String targetId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(moderationService.reportsByTarget(targetType, targetId, pageable(page, size))));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}