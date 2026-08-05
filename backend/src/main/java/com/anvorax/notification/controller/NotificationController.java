package com.anvorax.notification.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.notification.dto.NotificationPreferenceRequest;
import com.anvorax.notification.dto.NotificationPreferenceResponse;
import com.anvorax.notification.dto.NotificationResponse;
import com.anvorax.notification.dto.UnreadCountResponse;
import com.anvorax.notification.entity.NotificationType;
import com.anvorax.notification.service.NotificationService;
import com.anvorax.security.AnvoraXUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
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

import java.util.UUID;

/**
 * The inbox is keyed to the real account, so every endpoint here takes the
 * authenticated principal rather than the active identity — switching to your
 * anonymous identity does not hide your notifications from you.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Inbox, read state and delivery preferences")
public class NotificationController {

	private final NotificationService notificationService;

	@GetMapping
	@Operation(summary = "The caller's inbox")
	public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> inbox(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@RequestParam(defaultValue = "false") boolean unreadOnly,
			@RequestParam(required = false) NotificationType type,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(notificationService.inbox(principal.getId(), unreadOnly, type,
				Pageables.of(page, size))));
	}

	@GetMapping("/unread-count")
	@Operation(summary = "Badge count for the header bell")
	public ResponseEntity<ApiResponse<UnreadCountResponse>> unreadCount(
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(
				new UnreadCountResponse(notificationService.unreadCount(principal.getId()))));
	}

	@PostMapping("/{notificationId}/read")
	@Operation(summary = "Mark one notification read")
	public ResponseEntity<ApiResponse<Void>> markRead(@AuthenticationPrincipal AnvoraXUserDetails principal,
			@PathVariable UUID notificationId) {
		notificationService.markRead(principal.getId(), notificationId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Marked read"));
	}

	@PostMapping("/read-all")
	@Operation(summary = "Mark the whole inbox read")
	public ResponseEntity<ApiResponse<Integer>> markAllRead(@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(notificationService.markAllRead(principal.getId()), "Marked read"));
	}

	@DeleteMapping("/{notificationId}")
	@Operation(summary = "Delete one notification")
	public ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal AnvoraXUserDetails principal,
			@PathVariable UUID notificationId) {
		notificationService.delete(principal.getId(), notificationId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@DeleteMapping
	@Operation(summary = "Clear the inbox")
	public ResponseEntity<ApiResponse<Integer>> clear(@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(notificationService.clear(principal.getId()), "Inbox cleared"));
	}

	@GetMapping("/preferences")
	@Operation(summary = "Read delivery preferences")
	public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> preferences(
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(ApiResponse.ok(notificationService.preferences(principal.getId())));
	}

	@PatchMapping("/preferences")
	@Operation(summary = "Update delivery preferences")
	public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> updatePreferences(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@RequestBody NotificationPreferenceRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(
				notificationService.updatePreferences(principal.getId(), request), "Preferences updated"));
	}
}
