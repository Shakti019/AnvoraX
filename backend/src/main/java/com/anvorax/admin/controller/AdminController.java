package com.anvorax.admin.controller;

import com.anvorax.admin.model.AdminModels.AdminDashboardResponse;
import com.anvorax.admin.service.AdminService;
import com.anvorax.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Operations for the admin panel")
public class AdminController {

	private final AdminService adminService;

	@GetMapping("/dashboard")
	@Operation(summary = "Admin dashboard summary")
	public ResponseEntity<ApiResponse<AdminDashboardResponse>> dashboard() {
		return ResponseEntity.ok(ApiResponse.ok(adminService.dashboard()));
	}
}