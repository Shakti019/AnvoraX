package com.anvorax.video.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.video.dto.PlaylistRequest;
import com.anvorax.video.dto.PlaylistResponse;
import com.anvorax.video.service.PlaylistService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/playlists")
@RequiredArgsConstructor
@Tag(name = "Playlists", description = "Ordered video collections")
public class PlaylistController {

	private final PlaylistService playlistService;
	private final IdentityContextResolver identity;

	@PostMapping
	@Operation(summary = "Create a playlist")
	public ResponseEntity<ApiResponse<PlaylistResponse>> create(@Valid @RequestBody PlaylistRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(playlistService.create(identity.require(), request), "Playlist created"));
	}

	@GetMapping("/{playlistId}")
	@Operation(summary = "Read a playlist with its videos in play order")
	public ResponseEntity<ApiResponse<PlaylistResponse>> get(@PathVariable String playlistId) {
		return ResponseEntity.ok(ApiResponse.ok(playlistService.get(identity.require(), playlistId)));
	}

	@PatchMapping("/{playlistId}")
	@Operation(summary = "Rename or re-describe a playlist you own")
	public ResponseEntity<ApiResponse<PlaylistResponse>> update(@PathVariable String playlistId,
			@Valid @RequestBody PlaylistRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(playlistService.update(identity.require(), playlistId, request),
				"Updated"));
	}

	@DeleteMapping("/{playlistId}")
	@Operation(summary = "Delete a playlist you own")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String playlistId) {
		playlistService.delete(identity.require(), playlistId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@PostMapping("/{playlistId}/videos/{videoId}")
	@Operation(summary = "Append a video to the playlist")
	public ResponseEntity<ApiResponse<PlaylistResponse>> addVideo(@PathVariable String playlistId,
			@PathVariable String videoId) {
		return ResponseEntity.ok(ApiResponse.ok(playlistService.addVideo(identity.require(), playlistId, videoId),
				"Added"));
	}

	@DeleteMapping("/{playlistId}/videos/{videoId}")
	@Operation(summary = "Remove a video from the playlist")
	public ResponseEntity<ApiResponse<PlaylistResponse>> removeVideo(@PathVariable String playlistId,
			@PathVariable String videoId) {
		return ResponseEntity.ok(ApiResponse.ok(playlistService.removeVideo(identity.require(), playlistId, videoId),
				"Removed"));
	}

	@PutMapping("/{playlistId}/videos/{videoId}/position")
	@Operation(summary = "Move a video to a new position — array order is play order")
	public ResponseEntity<ApiResponse<PlaylistResponse>> reorder(@PathVariable String playlistId,
			@PathVariable String videoId, @RequestParam int position) {
		return ResponseEntity.ok(ApiResponse.ok(
				playlistService.reorder(identity.require(), playlistId, videoId, position), "Reordered"));
	}

	@GetMapping("/by/{ownerActorId}")
	@Operation(summary = "Playlists belonging to an actor")
	public ResponseEntity<ApiResponse<PageResponse<PlaylistResponse>>> byOwner(@PathVariable String ownerActorId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(playlistService.byOwner(identity.require(), ownerActorId,
				Pageables.of(page, size))));
	}
}
