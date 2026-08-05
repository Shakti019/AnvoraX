package com.anvorax.engagement.controller;

import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.model.ContentType;
import com.anvorax.engagement.dto.BookmarkRequest;
import com.anvorax.engagement.dto.BookmarkResponse;
import com.anvorax.engagement.dto.EngagementStateResponse;
import com.anvorax.engagement.entity.ReactionType;
import com.anvorax.engagement.service.EngagementService;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.security.AnvoraXUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/engagement")
@RequiredArgsConstructor
@Tag(name = "Engagement", description = "Likes, dislikes and bookmarks for every content type")
public class EngagementController {

	private final EngagementService engagementService;
	private final IdentityContextResolver identity;

	@PostMapping("/{contentType}/{contentId}/like")
	@Operation(summary = "Like content, or remove an existing like")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> like(@PathVariable String contentType,
			@PathVariable String contentId) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.react(identity.require(),
				ContentIndex.parse(contentType), contentId, ReactionType.LIKE)));
	}

	@PostMapping("/{contentType}/{contentId}/dislike")
	@Operation(summary = "Dislike content, or remove an existing dislike")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> dislike(@PathVariable String contentType,
			@PathVariable String contentId) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.react(identity.require(),
				ContentIndex.parse(contentType), contentId, ReactionType.DISLIKE)));
	}

	@DeleteMapping("/{contentType}/{contentId}/reaction")
	@Operation(summary = "Clear any reaction on this content")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> clear(@PathVariable String contentType,
			@PathVariable String contentId) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.clearReaction(identity.require(),
				ContentIndex.parse(contentType), contentId)));
	}

	@PostMapping("/{contentType}/{contentId}/bookmark")
	@Operation(summary = "Save content to a private collection")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> bookmark(@PathVariable String contentType,
			@PathVariable String contentId, @RequestBody(required = false) BookmarkRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.bookmark(identity.require(),
				ContentIndex.parse(contentType), contentId, request == null ? null : request.collectionName())));
	}

	@DeleteMapping("/{contentType}/{contentId}/bookmark")
	@Operation(summary = "Remove a saved item")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> removeBookmark(@PathVariable String contentType,
			@PathVariable String contentId) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.removeBookmark(identity.require(),
				ContentIndex.parse(contentType), contentId)));
	}

	@GetMapping("/{contentType}/{contentId}/state")
	@Operation(summary = "The caller's reaction and bookmark state for one item")
	public ResponseEntity<ApiResponse<EngagementStateResponse>> state(@PathVariable String contentType,
			@PathVariable String contentId) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.state(identity.require(),
				ContentIndex.parse(contentType), contentId)));
	}

	@GetMapping("/bookmarks")
	@Operation(summary = "The caller's saved items")
	public ResponseEntity<ApiResponse<PageResponse<BookmarkResponse>>> bookmarks(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@RequestParam(required = false) String contentType,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		ContentType type = contentType == null ? null : ContentIndex.parse(contentType);
		return ResponseEntity.ok(ApiResponse.ok(engagementService.bookmarks(principal.getId(), type,
				PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100)))));
	}

	@GetMapping("/bookmarks/collections")
	@Operation(summary = "Distinct collection names the caller has used")
	public ResponseEntity<ApiResponse<List<String>>> collections(
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(engagementService.collections(principal.getId())));
	}
}
