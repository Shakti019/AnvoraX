package com.anvorax.identity.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.identity.dto.AnonymousIdentityResponse;
import com.anvorax.identity.dto.IdentityOverviewResponse;
import com.anvorax.identity.dto.SwitchIdentityRequest;
import com.anvorax.identity.dto.SwitchIdentityResponse;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.identity.service.AnonymousIdentityService;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.identity.service.IdentityTokenService;
import com.anvorax.security.AnvoraXUserDetails;
import com.anvorax.user.dto.PublicUserResponse;
import com.anvorax.user.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity")
@RequiredArgsConstructor
@Tag(name = "Identity", description = "Dual Identity System - switch between public and anonymous")
public class IdentityController {

	private final AnonymousIdentityService anonymousIdentityService;
	private final IdentityTokenService identityTokenService;
	private final IdentityContextResolver identityContextResolver;

	@GetMapping("/me")
	@Operation(summary = "Both faces of the caller's own account")
	public ResponseEntity<ApiResponse<IdentityOverviewResponse>> myIdentities(
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		User user = principal.getUser();
		AnonymousIdentityResponse anonymous = anonymousIdentityService.findFor(user.getId())
				.map(anonymousIdentityService::toResponse)
				.orElse(null);
		return ResponseEntity.ok(ApiResponse.ok(new IdentityOverviewResponse(
				identityContextResolver.require().mode(),
				new PublicUserResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getAvatarUrl(),
						user.getBio()),
				anonymous)));
	}

	@PostMapping("/anonymous")
	@Operation(summary = "Create the anonymous identity for this account if it does not exist yet")
	public ResponseEntity<ApiResponse<AnonymousIdentityResponse>> createAnonymous(
			@AuthenticationPrincipal AnvoraXUserDetails principal) {
		var identity = anonymousIdentityService.getOrCreateFor(principal.getUser());
		return ResponseEntity.ok(ApiResponse.ok(anonymousIdentityService.toResponse(identity)));
	}

	@PostMapping("/switch")
	@Operation(summary = "Switch the active identity and receive a re-scoped access token")
	public ResponseEntity<ApiResponse<SwitchIdentityResponse>> switchIdentity(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@Valid @RequestBody SwitchIdentityRequest request) {

		IdentityMode target = request.mode();
		var issued = identityTokenService.issueFor(principal.getUser(), target);
		return ResponseEntity.ok(ApiResponse.ok(new SwitchIdentityResponse(
				issued.token(), "Bearer", issued.expiresIn(), target, issued.identity().displayHandle()),
				"Now acting as " + target));
	}
}
