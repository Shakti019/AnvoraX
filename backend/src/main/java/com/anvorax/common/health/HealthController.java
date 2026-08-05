package com.anvorax.common.health;

import com.anvorax.common.health.HealthService.DatabaseHealthReport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
@RequiredArgsConstructor
@Tag(name = "Health", description = "Service and datastore reachability")
public class HealthController {

	private final HealthService healthService;

	@GetMapping
	@Operation(summary = "Liveness probe")
	public ResponseEntity<Map<String, String>> health() {
		return ResponseEntity.ok(Map.of("status", "UP", "service", "anvorax"));
	}

	@GetMapping("/db")
	@Operation(summary = "Check Supabase PostgreSQL and MongoDB Atlas connectivity")
	public ResponseEntity<DatabaseHealthReport> databases() {
		DatabaseHealthReport report = healthService.checkAll();
		return ResponseEntity.status(report.allConnected() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
				.body(report);
	}
}
