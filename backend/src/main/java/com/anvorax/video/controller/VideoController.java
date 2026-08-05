package com.anvorax.video.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.model.ContentType;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.video.dto.CreateVideoRequest;
import com.anvorax.video.dto.UpdateVideoRequest;
import com.anvorax.video.dto.VideoResponse;
import com.anvorax.video.dto.WatchHistoryResponse;
import com.anvorax.video.dto.WatchProgressRequest;
import com.anvorax.video.service.VideoService;
import com.anvorax.video.service.WatchHistoryService;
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
@RequestMapping("/api/v1/videos")
@RequiredArgsConstructor
@Tag(name = "Videos", description = "Long-form video upload, playback, watch history")
public class VideoController {

	private final VideoService videoService;
	private final WatchHistoryService watchHistoryService;
	private final IdentityContextResolver identity;

	@PostMapping
	@Operation(summary = "Publish a video against a previously uploaded media key")
	public ResponseEntity<ApiResponse<VideoResponse>> create(@Valid @RequestBody CreateVideoRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(videoService.create(identity.require(), request), "Video published"));
	}

	@GetMapping("/{videoId}")
	@Operation(summary = "Video metadata and the caller's viewer state")
	public ResponseEntity<ApiResponse<VideoResponse>> get(@PathVariable String videoId) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.get(identity.require(), videoId)));
	}

	@PatchMapping("/{videoId}")
	@Operation(summary = "Edit a video you own")
	public ResponseEntity<ApiResponse<VideoResponse>> update(@PathVariable String videoId,
			@Valid @RequestBody UpdateVideoRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.update(identity.require(), videoId, request), "Updated"));
	}

	@DeleteMapping("/{videoId}")
	@Operation(summary = "Delete a video you own")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String videoId) {
		videoService.delete(identity.require(), videoId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@PostMapping("/{videoId}/view")
	@Operation(summary = "Register a view — called once playback actually starts, not on page load")
	public ResponseEntity<ApiResponse<Void>> view(@PathVariable String videoId) {
		videoService.registerView(identity.require(), videoId);
		return ResponseEntity.ok(ApiResponse.ok(null, "View recorded"));
	}

	@PostMapping("/{videoId}/progress")
	@Operation(summary = "Report player position so playback resumes on the next visit")
	public ResponseEntity<ApiResponse<Void>> progress(@PathVariable String videoId,
			@Valid @RequestBody WatchProgressRequest request) {
		watchHistoryService.recordProgress(identity.require(), ContentType.VIDEO, videoId, request);
		return ResponseEntity.ok(ApiResponse.ok(null, "Progress saved"));
	}

	@GetMapping("/explore")
	@Operation(summary = "Recent public videos")
	public ResponseEntity<ApiResponse<PageResponse<VideoResponse>>> explore(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.explore(identity.require(), Pageables.of(page, size))));
	}

	@GetMapping("/subscriptions")
	@Operation(summary = "Videos from creators the caller follows")
	public ResponseEntity<ApiResponse<PageResponse<VideoResponse>>> subscriptions(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.subscriptions(identity.require(),
				Pageables.of(page, size))));
	}

	@GetMapping("/by/{username}")
	@Operation(summary = "A creator's public-identity videos")
	public ResponseEntity<ApiResponse<PageResponse<VideoResponse>>> byUsername(@PathVariable String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.byUsername(identity.require(), username,
				Pageables.of(page, size))));
	}

	@GetMapping("/category/{category}")
	@Operation(summary = "Public videos in a category")
	public ResponseEntity<ApiResponse<PageResponse<VideoResponse>>> byCategory(@PathVariable String category,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.byCategory(identity.require(), category,
				Pageables.of(page, size))));
	}

	@GetMapping("/tag/{tag}")
	@Operation(summary = "Public videos carrying a tag")
	public ResponseEntity<ApiResponse<PageResponse<VideoResponse>>> byTag(@PathVariable String tag,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(videoService.byTag(identity.require(), tag,
				Pageables.of(page, size))));
	}

	@GetMapping("/history")
	@Operation(summary = "The caller's watch history — always the real account, never the anonymous identity")
	public ResponseEntity<ApiResponse<PageResponse<WatchHistoryResponse>>> history(
			@RequestParam(required = false) ContentType contentType,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(watchHistoryService.history(identity.require(), contentType,
				Pageables.of(page, size))));
	}

	@DeleteMapping("/history")
	@Operation(summary = "Clear the caller's watch history")
	public ResponseEntity<ApiResponse<Void>> clearHistory() {
		watchHistoryService.clear(identity.require());
		return ResponseEntity.ok(ApiResponse.ok(null, "History cleared"));
	}

	@GetMapping("/continue-watching")
	@Operation(summary = "Partially watched videos, most recent first")
	public ResponseEntity<ApiResponse<List<WatchHistoryResponse>>> continueWatching(
			@RequestParam(defaultValue = "12") int size) {
		return ResponseEntity.ok(ApiResponse.ok(watchHistoryService.continueWatching(identity.require(),
				Pageables.of(0, size))));
	}
}
