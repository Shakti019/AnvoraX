package com.anvorax.comment.controller;

import com.anvorax.comment.dto.CommentResponse;
import com.anvorax.comment.dto.CreateCommentRequest;
import com.anvorax.comment.dto.UpdateCommentRequest;
import com.anvorax.comment.service.CommentService;
import com.anvorax.comment.service.CommentService.SortOrder;
import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.web.Pageables;
import com.anvorax.identity.service.IdentityContextResolver;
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
@RequestMapping("/api/v1/comments")
@RequiredArgsConstructor
@Tag(name = "Comments", description = "Comments and nested replies on any content type")
public class CommentController {

	private final CommentService commentService;
	private final IdentityContextResolver identity;

	@PostMapping("/{contentType}/{contentId}")
	@Operation(summary = "Comment on content, or reply to another comment")
	public ResponseEntity<ApiResponse<CommentResponse>> create(@PathVariable String contentType,
			@PathVariable String contentId, @Valid @RequestBody CreateCommentRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
				commentService.create(identity.require(), ContentIndex.parse(contentType), contentId, request),
				"Comment posted"));
	}

	@GetMapping("/{contentType}/{contentId}")
	@Operation(summary = "Top-level comments with reply previews")
	public ResponseEntity<ApiResponse<PageResponse<CommentResponse>>> forContent(@PathVariable String contentType,
			@PathVariable String contentId,
			@RequestParam(defaultValue = "TOP") SortOrder sort,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(commentService.forContent(identity.require(),
				ContentIndex.parse(contentType), contentId, sort, Pageables.of(page, size))));
	}

	@GetMapping("/{commentId}/replies")
	@Operation(summary = "Paged replies to a comment")
	public ResponseEntity<ApiResponse<PageResponse<CommentResponse>>> replies(@PathVariable String commentId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(commentService.replies(identity.require(), commentId,
				Pageables.of(page, size))));
	}

	@GetMapping("/{commentId}/thread")
	@Operation(summary = "The whole subtree under a top-level comment")
	public ResponseEntity<ApiResponse<List<CommentResponse>>> thread(@PathVariable String commentId) {
		return ResponseEntity.ok(ApiResponse.ok(commentService.thread(identity.require(), commentId)));
	}

	@PatchMapping("/{commentId}")
	@Operation(summary = "Edit your own comment")
	public ResponseEntity<ApiResponse<CommentResponse>> update(@PathVariable String commentId,
			@Valid @RequestBody UpdateCommentRequest request) {
		return ResponseEntity.ok(
				ApiResponse.ok(commentService.update(identity.require(), commentId, request), "Comment updated"));
	}

	@DeleteMapping("/{commentId}")
	@Operation(summary = "Delete your own comment")
	public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String commentId) {
		commentService.delete(identity.require(), commentId);
		return ResponseEntity.ok(ApiResponse.ok(null, "Comment deleted"));
	}

	@PostMapping("/{commentId}/pin")
	@Operation(summary = "Pin a comment on your own content")
	public ResponseEntity<ApiResponse<CommentResponse>> pin(@PathVariable String commentId) {
		return ResponseEntity.ok(ApiResponse.ok(commentService.pin(identity.require(), commentId, true), "Pinned"));
	}

	@DeleteMapping("/{commentId}/pin")
	@Operation(summary = "Unpin a comment")
	public ResponseEntity<ApiResponse<CommentResponse>> unpin(@PathVariable String commentId) {
		return ResponseEntity.ok(
				ApiResponse.ok(commentService.pin(identity.require(), commentId, false), "Unpinned"));
	}
}
