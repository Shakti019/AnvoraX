package com.anvorax.recommendation.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.recommendation.model.RecommendationModels.FeedResponse;
import com.anvorax.recommendation.service.RecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
@Tag(name = "Recommendations", description = "Ranked feeds and exploration surfaces")
public class RecommendationController {

	private final RecommendationService recommendationService;
	private final IdentityContextResolver identity;

	@GetMapping("/feed")
	@Operation(summary = "Ranked feed for the caller")
	public ResponseEntity<ApiResponse<FeedResponse>> feed(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "24") int size) {
		return ResponseEntity.ok(ApiResponse.ok(recommendationService.feed(identity.require(), pageable(page, size))));
	}

	@GetMapping("/explore")
	@Operation(summary = "Discovery feed")
	public ResponseEntity<ApiResponse<FeedResponse>> explore(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "24") int size) {
		return ResponseEntity.ok(ApiResponse.ok(recommendationService.explore(pageable(page, size))));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}