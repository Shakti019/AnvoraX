package com.anvorax.analytics.controller;

import com.anvorax.analytics.model.AnalyticsModels.CreatorAnalyticsResponse;
import com.anvorax.analytics.model.AnalyticsModels.PlatformAnalyticsResponse;
import com.anvorax.analytics.service.AnalyticsService;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.identity.service.IdentityContextResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Creator and platform analytics")
public class AnalyticsController {

	private final AnalyticsService analyticsService;
	private final IdentityContextResolver identity;

	@GetMapping("/me")
	@Operation(summary = "Creator analytics for the caller")
	public ResponseEntity<ApiResponse<CreatorAnalyticsResponse>> me() {
		return ResponseEntity.ok(ApiResponse.ok(analyticsService.creator(identity.require())));
	}

	@GetMapping("/platform")
	@Operation(summary = "Platform-wide aggregate analytics")
	public ResponseEntity<ApiResponse<PlatformAnalyticsResponse>> platform() {
		return ResponseEntity.ok(ApiResponse.ok(analyticsService.platform()));
	}
}