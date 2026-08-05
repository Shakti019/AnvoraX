package com.anvorax.story.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.story.dto.CreateStoryRequest;
import com.anvorax.story.dto.HighlightRequest;
import com.anvorax.story.dto.HighlightResponse;
import com.anvorax.story.dto.StoryReelResponse;
import com.anvorax.story.dto.StoryResponse;
import com.anvorax.story.dto.StoryViewerResponse;
import com.anvorax.story.service.StoryHighlightService;
import com.anvorax.story.service.StoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stories")
@RequiredArgsConstructor
@Tag(name = "Stories", description = "24-hour ephemeral frames, viewers and highlights")
public class StoryController {

	private final StoryService storyService;
	private final StoryHighlightService highlightService;
	private final IdentityContextResolver identity;

	@PostMapping
	@Operation(summary = "Post a story frame")
	public ResponseEntity<ApiResponse<StoryResponse>> create(@Valid @RequestBody CreateStoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(storyService.create(identity.require(), request), "Story posted"));
	}

	@GetMapping("/reels")
	@Operation(summary = "The story bar — one ring per author, unseen first")
	public ResponseEntity<ApiResponse<List<StoryReelResponse>>> reels() {
		return ResponseEntity.ok(ApiResponse.ok(storyService.reels(identity.require())));
	}

	@GetMapping("/reels/{username}")
	@Operation(summary = "One creator's live frames in playback order")
	public ResponseEntity<ApiResponse<StoryReelResponse>> reel(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(storyService.reelFor(identity.require(), username)));
	}

	@GetMapping("/me")
	@Operation(summary = "The caller's own live frames")
	public ResponseEntity<ApiResponse<List<StoryResponse>>> mine() {
		return ResponseEntity.ok(ApiResponse.ok(storyService.mine(identity.require())));
	}

	@GetMapping("/{storyId}")
	@Operation(summary = "Read one frame")
	public ResponseEntity<ApiResponse<StoryResponse>> get(@PathVariable String storyId) {
		return ResponseEntity.ok(ApiResponse.ok(storyService.get(identity.require(), storyId)));
	}

	@DeleteMapping("/{storyId}")
	@Operation(summary = "Delete a frame you posted")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String storyId) {
		storyService.delete(identity.require(), storyId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@PostMapping("/{storyId}/seen")
	@Operation(summary = "Mark a frame watched — idempotent, so re-watching does not inflate the count")
	public ResponseEntity<ApiResponse<Void>> seen(@PathVariable String storyId,
			@RequestParam(required = false) String reaction) {
		storyService.markSeen(identity.require(), storyId, reaction);
		return ResponseEntity.ok(ApiResponse.ok(null, "Seen"));
	}

	@GetMapping("/{storyId}/viewers")
	@Operation(summary = "Who watched — author only")
	public ResponseEntity<ApiResponse<PageResponse<StoryViewerResponse>>> viewers(@PathVariable String storyId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
		return ResponseEntity.ok(ApiResponse.ok(storyService.viewers(identity.require(), storyId,
				Pageables.of(page, size))));
	}

	@PostMapping("/highlights")
	@Operation(summary = "Create a highlight shelf")
	public ResponseEntity<ApiResponse<HighlightResponse>> createHighlight(@Valid @RequestBody HighlightRequest req) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(highlightService.create(identity.require(), req), "Highlight created"));
	}

	@PatchMapping("/highlights/{highlightId}")
	@Operation(summary = "Rename a highlight")
	public ResponseEntity<ApiResponse<HighlightResponse>> updateHighlight(@PathVariable String highlightId,
			@Valid @RequestBody HighlightRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(highlightService.update(identity.require(), highlightId, request),
				"Updated"));
	}

	@DeleteMapping("/highlights/{highlightId}")
	@Operation(summary = "Delete a highlight — its frames become expirable again")
	public ResponseEntity<ApiResponse<Void>> deleteHighlight(@PathVariable String highlightId) {
		highlightService.delete(identity.require(), highlightId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@GetMapping("/highlights/{highlightId}")
	@Operation(summary = "Read a highlight with its frames")
	public ResponseEntity<ApiResponse<HighlightResponse>> highlight(@PathVariable String highlightId) {
		return ResponseEntity.ok(ApiResponse.ok(highlightService.get(identity.require(), highlightId)));
	}

	@PostMapping("/highlights/{highlightId}/stories/{storyId}")
	@Operation(summary = "Pin a frame into a highlight so it outlives the 24-hour window")
	public ResponseEntity<ApiResponse<HighlightResponse>> addToHighlight(@PathVariable String highlightId,
			@PathVariable String storyId) {
		return ResponseEntity.ok(ApiResponse.ok(highlightService.addStory(identity.require(), highlightId, storyId),
				"Added"));
	}

	@DeleteMapping("/highlights/{highlightId}/stories/{storyId}")
	@Operation(summary = "Remove a frame from a highlight")
	public ResponseEntity<ApiResponse<HighlightResponse>> removeFromHighlight(@PathVariable String highlightId,
			@PathVariable String storyId) {
		return ResponseEntity.ok(ApiResponse.ok(highlightService.removeStory(identity.require(), highlightId, storyId),
				"Removed"));
	}

	@GetMapping("/highlights/by/{ownerActorId}")
	@Operation(summary = "Highlight shelves on a profile")
	public ResponseEntity<ApiResponse<List<HighlightResponse>>> highlightsByOwner(@PathVariable String ownerActorId) {
		return ResponseEntity.ok(ApiResponse.ok(highlightService.byOwner(identity.require(), ownerActorId)));
	}
}
