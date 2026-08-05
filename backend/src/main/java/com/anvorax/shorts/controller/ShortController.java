package com.anvorax.shorts.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.shorts.dto.CreateShortRequest;
import com.anvorax.shorts.dto.ShortResponse;
import com.anvorax.shorts.dto.ShortViewRequest;
import com.anvorax.shorts.dto.UpdateShortRequest;
import com.anvorax.shorts.service.ShortService;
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

@RestController
@RequestMapping("/api/v1/shorts")
@RequiredArgsConstructor
@Tag(name = "Shorts", description = "Short vertical video, ranked feed, sounds and remixes")
public class ShortController {

	private final ShortService shortService;
	private final IdentityContextResolver identity;

	@PostMapping
	@Operation(summary = "Publish a short")
	public ResponseEntity<ApiResponse<ShortResponse>> create(@Valid @RequestBody CreateShortRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(shortService.create(identity.require(), request), "Short published"));
	}

	@GetMapping("/{shortId}")
	@Operation(summary = "Read one short")
	public ResponseEntity<ApiResponse<ShortResponse>> get(@PathVariable String shortId) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.get(identity.require(), shortId)));
	}

	@PatchMapping("/{shortId}")
	@Operation(summary = "Edit a short you own")
	public ResponseEntity<ApiResponse<ShortResponse>> update(@PathVariable String shortId,
			@Valid @RequestBody UpdateShortRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.update(identity.require(), shortId, request), "Updated"));
	}

	@DeleteMapping("/{shortId}")
	@Operation(summary = "Delete a short you own")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String shortId) {
		shortService.delete(identity.require(), shortId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@GetMapping("/feed")
	@Operation(summary = "The vertical feed, ranked and de-duplicated against what the viewer has already seen")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> feed(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.feed(identity.require(), Pageables.of(page, size))));
	}

	@GetMapping("/trending")
	@Operation(summary = "Highest-scoring shorts of the last 48 hours")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> trending(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.trending(identity.require(), Pageables.of(page, size))));
	}

	@GetMapping("/following")
	@Operation(summary = "Shorts from creators the caller follows")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> following(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.following(identity.require(), Pageables.of(page, size))));
	}

	@GetMapping("/by/{username}")
	@Operation(summary = "A creator's public-identity shorts")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> byUsername(@PathVariable String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.byUsername(identity.require(), username,
				Pageables.of(page, size))));
	}

	@GetMapping("/hashtag/{hashtag}")
	@Operation(summary = "Shorts carrying a hashtag")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> byHashtag(@PathVariable String hashtag,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.byHashtag(identity.require(), hashtag,
				Pageables.of(page, size))));
	}

	@GetMapping("/sound/{soundId}")
	@Operation(summary = "Every short using a sound")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> bySound(@PathVariable String soundId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.bySound(identity.require(), soundId,
				Pageables.of(page, size))));
	}

	@GetMapping("/{shortId}/remixes")
	@Operation(summary = "Shorts filmed in response to this one")
	public ResponseEntity<ApiResponse<PageResponse<ShortResponse>>> remixes(@PathVariable String shortId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(shortService.remixes(identity.require(), shortId,
				Pageables.of(page, size))));
	}

	@PostMapping("/{shortId}/view")
	@Operation(summary = "Record a view with watch time and completion — the primary ranking signal")
	public ResponseEntity<ApiResponse<Void>> view(@PathVariable String shortId,
			@RequestBody(required = false) ShortViewRequest request) {
		shortService.registerView(identity.require(), shortId, request);
		return ResponseEntity.ok(ApiResponse.ok(null, "View recorded"));
	}

	@PostMapping("/{shortId}/share")
	@Operation(summary = "Record a share")
	public ResponseEntity<ApiResponse<Void>> share(@PathVariable String shortId) {
		shortService.registerShare(identity.require(), shortId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Share recorded"));
	}
}
