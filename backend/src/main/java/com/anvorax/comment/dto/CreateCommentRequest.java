package com.anvorax.comment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
		@NotBlank(message = "A comment cannot be empty")
		@Size(max = 2000, message = "A comment can be at most 2000 characters") String text,
		String parentCommentId) {
}
