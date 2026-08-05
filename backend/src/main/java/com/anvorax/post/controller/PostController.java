package com.anvorax.post.controller;

import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.post.dto.CreatePostRequest;
import com.anvorax.post.dto.PostResponse;
import com.anvorax.post.dto.UpdatePostRequest;
import com.anvorax.post.service.PostService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "Posts", description = "Text posts, threads, reposts and hashtags")
public class PostController {

	private final PostService postService;
	private final IdentityContextResolver identity;

	@PostMapping
	@Operation(summary = "Publish a post under the caller's active identity")
	public ResponseEntity<ApiResponse<PostResponse>> create(@Valid @RequestBody CreatePostRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(postService.create(identity.require(), request), "Posted"));
	}

	@GetMapping("/{postId}")
	@Operation(summary = "Read one post")
	public ResponseEntity<ApiResponse<PostResponse>> get(@PathVariable String postId) {
		return ResponseEntity.ok(ApiResponse.ok(postService.get(identity.require(), postId)));
	}

	@PatchMapping("/{postId}")
	@Operation(summary = "Edit a post you authored")
	public ResponseEntity<ApiResponse<PostResponse>> update(@PathVariable String postId,
			@Valid @RequestBody UpdatePostRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(postService.update(identity.require(), postId, request), "Updated"));
	}

	@DeleteMapping("/{postId}")
	@Operation(summary = "Delete a post you authored")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String postId) {
		postService.delete(identity.require(), postId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Deleted"));
	}

	@GetMapping("/feed")
	@Operation(summary = "Posts from accounts the caller follows")
	public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> feed(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(postService.followingFeed(identity.require(),
				Pageables.of(page, size))));
	}

	@GetMapping("/explore")
	@Operation(summary = "Recent public posts")
	public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> explore(
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(postService.explore(identity.require(), Pageables.of(page, size))));
	}

	@GetMapping("/by/{username}")
	@Operation(summary = "A creator's public-identity posts")
	public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> byUsername(@PathVariable String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(postService.byUsername(identity.require(), username,
				Pageables.of(page, size))));
	}

	@GetMapping("/hashtag/{hashtag}")
	@Operation(summary = "Posts carrying a hashtag")
	public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> byHashtag(@PathVariable String hashtag,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(postService.byHashtag(identity.require(), hashtag,
				Pageables.of(page, size))));
	}

	@GetMapping("/{postId}/thread")
	@Operation(summary = "The full conversation a post belongs to")
	public ResponseEntity<ApiResponse<List<PostResponse>>> thread(@PathVariable String postId) {
		return ResponseEntity.ok(ApiResponse.ok(postService.thread(identity.require(), postId)));
	}

	@GetMapping("/mentions")
	@Operation(summary = "Posts mentioning a username")
	public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> mentions(@RequestParam String username,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(postService.mentioning(identity.require(), username,
				Pageables.of(page, size))));
	}
}
