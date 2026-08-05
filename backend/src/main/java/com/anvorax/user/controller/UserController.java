package com.anvorax.user.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.security.AnvoraXUserDetails;
import com.anvorax.user.dto.PublicUserResponse;
import com.anvorax.user.dto.UpdateUserRequest;
import com.anvorax.user.dto.UserResponse;
import com.anvorax.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Account profile management")
public class UserController {

	private final UserService userService;

	@GetMapping("/me")
	@Operation(summary = "The caller's own full profile")
	public ResponseEntity<ApiResponse<UserResponse>> me(@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(userService.getOwnProfile(principal.getId())));
	}

	@PatchMapping("/me")
	@Operation(summary = "Update display name, avatar or bio")
	public ResponseEntity<ApiResponse<UserResponse>> updateMe(@AuthenticationPrincipal AnvoraXUserDetails principal,
			@Valid @RequestBody UpdateUserRequest request) {
		return ResponseEntity.ok(
				ApiResponse.ok(userService.updateOwnProfile(principal.getId(), request), "Profile updated"));
	}

	@GetMapping("/{username}")
	@Operation(summary = "Public profile lookup by username")
	public ResponseEntity<ApiResponse<PublicUserResponse>> byUsername(@PathVariable String username) {
		return ResponseEntity.ok(ApiResponse.ok(userService.getByUsername(username)));
	}
}
