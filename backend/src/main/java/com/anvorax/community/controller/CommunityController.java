package com.anvorax.community.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.community.model.CommunityModels;
import com.anvorax.community.model.CommunityModels.ChannelResponse;
import com.anvorax.community.model.CommunityModels.CommunityResponse;
import com.anvorax.community.model.CommunityModels.CreateChannelRequest;
import com.anvorax.community.model.CommunityModels.CreateCommunityRequest;
import com.anvorax.community.model.CommunityModels.MembershipResponse;
import com.anvorax.community.service.CommunityService;
import com.anvorax.identity.service.IdentityContextResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/communities")
@RequiredArgsConstructor
@Tag(name = "Communities", description = "Community spaces, channels and membership")
public class CommunityController {

	private final CommunityService communityService;
	private final IdentityContextResolver identity;

	@GetMapping
	@Operation(summary = "Browse communities")
	public ResponseEntity<ApiResponse<Page<CommunityResponse>>> list(@RequestParam(required = false) String query,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.search(identity.require(), query, pageable(page, size))));
	}

	@PostMapping
	@Operation(summary = "Create a community")
	public ResponseEntity<ApiResponse<CommunityResponse>> create(@Valid @RequestBody CreateCommunityRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.create(identity.require(), request), "Community created"));
	}

	@GetMapping("/{slug}")
	@Operation(summary = "Community details")
	public ResponseEntity<ApiResponse<CommunityResponse>> get(@PathVariable String slug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.getBySlug(identity.require(), slug)));
	}

	@GetMapping("/{slug}/membership")
	@Operation(summary = "My membership state")
	public ResponseEntity<ApiResponse<MembershipResponse>> membership(@PathVariable String slug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.membership(identity.require(), slug)));
	}

	@PostMapping("/{slug}/join")
	@Operation(summary = "Join a community")
	public ResponseEntity<ApiResponse<MembershipResponse>> join(@PathVariable String slug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.join(identity.require(), slug), "Joined community"));
	}

	@DeleteMapping("/{slug}/leave")
	@Operation(summary = "Leave a community")
	public ResponseEntity<ApiResponse<MembershipResponse>> leave(@PathVariable String slug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.leave(identity.require(), slug), "Left community"));
	}

	@GetMapping("/{slug}/channels")
	@Operation(summary = "List community channels")
	public ResponseEntity<ApiResponse<List<ChannelResponse>>> channels(@PathVariable String slug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.listChannels(identity.require(), slug)));
	}

	@PostMapping("/{slug}/channels")
	@Operation(summary = "Create a community channel")
	public ResponseEntity<ApiResponse<ChannelResponse>> createChannel(@PathVariable String slug,
			@Valid @RequestBody CreateChannelRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.createChannel(identity.require(), slug, request), "Channel created"));
	}

	@PostMapping("/{slug}/channels/{channelSlug}/join")
	@Operation(summary = "Join a channel")
	public ResponseEntity<ApiResponse<ChannelResponse>> joinChannel(@PathVariable String slug, @PathVariable String channelSlug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.joinChannel(identity.require(), slug, channelSlug), "Joined channel"));
	}

	@DeleteMapping("/{slug}/channels/{channelSlug}/leave")
	@Operation(summary = "Leave a channel")
	public ResponseEntity<ApiResponse<ChannelResponse>> leaveChannel(@PathVariable String slug, @PathVariable String channelSlug) {
		return ResponseEntity.ok(ApiResponse.ok(communityService.leaveChannel(identity.require(), slug, channelSlug), "Left channel"));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}