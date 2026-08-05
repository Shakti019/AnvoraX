package com.anvorax.auth.controller;

import com.anvorax.auth.dto.AuthResponse;
import com.anvorax.auth.dto.LoginRequest;
import com.anvorax.auth.dto.MeResponse;
import com.anvorax.auth.dto.RefreshTokenRequest;
import com.anvorax.auth.dto.RegisterRequest;
import com.anvorax.auth.service.AuthService;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.security.AnvoraXUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Registration, login and session lifecycle")
public class AuthController {

	private final AuthService authService;
	private final IdentityContextResolver identityContextResolver;

	@PostMapping("/register")
	@Operation(summary = "Create an account and start a session")
	public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request,
			HttpServletRequest httpRequest) {
		AuthResponse response = authService.register(request, deviceInfo(httpRequest));
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response, "Account created"));
	}

	@PostMapping("/login")
	@Operation(summary = "Exchange credentials for an access and refresh token")
	public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request,
			HttpServletRequest httpRequest) {
		return ResponseEntity.ok(ApiResponse.ok(authService.login(request, deviceInfo(httpRequest))));
	}

	@PostMapping("/refresh")
	@Operation(summary = "Rotate a refresh token for a new session")
	public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request,
			HttpServletRequest httpRequest) {
		return ResponseEntity.ok(ApiResponse.ok(authService.refresh(request.refreshToken(), deviceInfo(httpRequest))));
	}

	@PostMapping("/logout")
	@Operation(summary = "Revoke the presented refresh token")
	public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody RefreshTokenRequest request) {
		authService.logout(request.refreshToken());
		return ResponseEntity.ok(ApiResponse.ok(null, "Logged out"));
	}

	@GetMapping("/me")
	@Operation(summary = "Describe the caller under their currently active identity")
	public ResponseEntity<ApiResponse<MeResponse>> me(@AuthenticationPrincipal AnvoraXUserDetails principal) {
		return ResponseEntity.ok(
				ApiResponse.ok(authService.describe(principal.getUser(), identityContextResolver.require())));
	}

	private String deviceInfo(HttpServletRequest request) {
		String userAgent = request.getHeader("User-Agent");
		if (userAgent == null) {
			return null;
		}
		return userAgent.length() <= 512 ? userAgent : userAgent.substring(0, 512);
	}
}
