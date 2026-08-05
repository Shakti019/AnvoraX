package com.anvorax.profile.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.storage.StorageService;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.profile.dto.CreatorProfileResponse;
import com.anvorax.profile.dto.FollowStateResponse;
import com.anvorax.profile.dto.FollowUserResponse;
import com.anvorax.profile.dto.UpdateCreatorProfileRequest;
import com.anvorax.profile.service.FollowService;
import com.anvorax.profile.service.ProfileService;
import com.anvorax.security.AnvoraXUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/profiles")
@RequiredArgsConstructor
@Tag(name = "Profiles", description = "Creator pages and the follow graph")
public class ProfileController {

	private final ProfileService profileService;
	private final FollowService followService;
	private final IdentityContextResolver identity;
	private final StorageService storageService;

	@GetMapping("/{username}")
	@Operation(summary = "Creator profile with viewer-specific follow state")
	public ResponseEntity<ApiResponse<CreatorProfileResponse>> byUsername(@PathVariable String username,
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(
				profileService.getByUsername(username, principal == null ? null : principal.getId())));
	}

	@PatchMapping("/me")
	@Operation(summary = "Update the caller's creator page")
	public ResponseEntity<ApiResponse<CreatorProfileResponse>> updateMe(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@Valid @RequestBody UpdateCreatorProfileRequest request) {
		return ResponseEntity.ok(
				ApiResponse.ok(profileService.updateOwn(principal.getUser(), request), "Profile updated"));
	}

	@PostMapping("/me/banner")
	@Operation(summary = "Upload a profile banner")
	public ResponseEntity<ApiResponse<CreatorProfileResponse>> uploadBanner(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@RequestParam("file") MultipartFile file) {
		String url = storageService.url(storageService.store(file, "banners"));
		return ResponseEntity.ok(ApiResponse.ok(profileService.updateOwn(principal.getUser(),
				new UpdateCreatorProfileRequest(url, null, null, null)), "Banner updated"));
	}

	@PostMapping("/{username}/follow")
	@Operation(summary = "Follow a creator")
	public ResponseEntity<ApiResponse<FollowStateResponse>> follow(@PathVariable String username,
			@RequestParam(defaultValue = "false") boolean subscribe) {
		return ResponseEntity.ok(ApiResponse.ok(followService.follow(identity.require(), username, subscribe)));
	}

	@DeleteMapping("/{username}/follow")
	@Operation(summary = "Unfollow a creator")
	public ResponseEntity<ApiResponse<FollowStateResponse>> unfollow(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(followService.unfollow(identity.require(), username)));
	}

	@PostMapping("/{username}/subscribe")
	@Operation(summary = "Turn on upload notifications for a creator you follow")
	public ResponseEntity<ApiResponse<FollowStateResponse>> subscribe(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(followService.setSubscribed(identity.require(), username, true)));
	}

	@DeleteMapping("/{username}/subscribe")
	@Operation(summary = "Turn off upload notifications")
	public ResponseEntity<ApiResponse<FollowStateResponse>> unsubscribe(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(followService.setSubscribed(identity.require(), username, false)));
	}

	@GetMapping("/{username}/followers")
	@Operation(summary = "Paged follower list")
	public ResponseEntity<ApiResponse<PageResponse<FollowUserResponse>>> followers(@PathVariable String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(followService.followers(username, pageable(page, size))));
	}

	@GetMapping("/{username}/following")
	@Operation(summary = "Paged following list")
	public ResponseEntity<ApiResponse<PageResponse<FollowUserResponse>>> following(@PathVariable String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(followService.following(username, pageable(page, size))));
	}

	@GetMapping("/me/close-friends")
	@Operation(summary = "The caller's close-friends list")
	public ResponseEntity<ApiResponse<java.util.List<FollowUserResponse>>> closeFriends() {
		return ResponseEntity.ok(ApiResponse.ok(followService.closeFriends(identity.require())));
	}

	@PostMapping("/me/close-friends/{username}")
	@Operation(summary = "Add one of your followers to close friends")
	public ResponseEntity<ApiResponse<FollowStateResponse>> addCloseFriend(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(followService.setCloseFriend(identity.require(), username, true),
				"Added to close friends"));
	}

	@DeleteMapping("/me/close-friends/{username}")
	@Operation(summary = "Remove someone from close friends")
	public ResponseEntity<ApiResponse<FollowStateResponse>> removeCloseFriend(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(followService.setCloseFriend(identity.require(), username, false),
				"Removed from close friends"));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}
