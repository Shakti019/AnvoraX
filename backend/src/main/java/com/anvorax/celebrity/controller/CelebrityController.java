package com.anvorax.celebrity.controller;

import com.anvorax.celebrity.dto.CelebrityDtos.Badge;
import com.anvorax.celebrity.dto.CelebrityDtos.Board;
import com.anvorax.celebrity.dto.CelebrityDtos.Celebrity;
import com.anvorax.celebrity.dto.CelebrityDtos.Standing;
import com.anvorax.celebrity.service.CelebrityService;
import com.anvorax.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/celebrity")
@RequiredArgsConstructor
@Tag(name = "Celebrity", description = "The rotating 24-hour platform spotlight")
public class CelebrityController {

	private final CelebrityService celebrityService;

	@GetMapping
	@Operation(summary = "Spotlight, leaderboard and recent handovers in one call")
	public ResponseEntity<ApiResponse<Board>> board() {
		return ResponseEntity.ok(ApiResponse.ok(celebrityService.board()));
	}

	@GetMapping("/current")
	@Operation(summary = "The reigning celebrity, or null when the crown is vacant")
	public ResponseEntity<ApiResponse<Celebrity>> current() {
		return ResponseEntity.ok(ApiResponse.ok(celebrityService.current()));
	}

	@GetMapping("/leaderboard")
	@Operation(summary = "Top creators by 24-hour engagement score")
	public ResponseEntity<ApiResponse<List<Standing>>> leaderboard() {
		return ResponseEntity.ok(ApiResponse.ok(celebrityService.standings()));
	}

	@GetMapping("/badge/{actorId}")
	@Operation(summary = "Celebrity standing for one actor, for profile theming")
	public ResponseEntity<ApiResponse<Badge>> badge(@PathVariable UUID actorId) {
		return ResponseEntity.ok(ApiResponse.ok(celebrityService.badgeFor(actorId)));
	}

	/**
	 * Manual rescore. Admin-only because it is the one endpoint here that does
	 * real work per call — leaving it open would make the leaderboard a free way
	 * to hammer both datastores.
	 */
	@PostMapping("/recompute")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Force a scoring pass now")
	public ResponseEntity<ApiResponse<Board>> recompute() {
		celebrityService.refresh();
		return ResponseEntity.ok(ApiResponse.ok(celebrityService.board(), "Celebrity board recomputed"));
	}
}
