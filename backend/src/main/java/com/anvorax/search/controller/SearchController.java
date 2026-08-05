package com.anvorax.search.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.search.model.SearchModels.SearchResponse;
import com.anvorax.search.service.SearchService;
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
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Cross-store search and trending")
public class SearchController {

	private final SearchService searchService;

	@GetMapping
	@Operation(summary = "Search across content stores")
	public ResponseEntity<ApiResponse<SearchResponse>> search(@RequestParam String query,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "24") int size) {
		return ResponseEntity.ok(ApiResponse.ok(searchService.search(query, pageable(page, size))));
	}

	@GetMapping("/trending")
	@Operation(summary = "Trending content across stores")
	public ResponseEntity<ApiResponse<SearchResponse>> trending(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "24") int size) {
		return ResponseEntity.ok(ApiResponse.ok(searchService.trending(pageable(page, size))));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}