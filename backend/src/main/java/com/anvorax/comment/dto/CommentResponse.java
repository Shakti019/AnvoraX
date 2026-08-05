package com.anvorax.comment.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.ContentType;

import java.time.Instant;
import java.util.List;

public record CommentResponse(
		String id,
		AuthorView author,
		ContentType targetType,
		String targetId,
		String text,
		String parentCommentId,
		String rootCommentId,
		int depth,
		List<String> mentions,
		long likeCount,
		long dislikeCount,
		long replyCount,
		boolean pinned,
		boolean edited,
		boolean flagged,
		Instant createdAt,
		boolean liked,
		boolean disliked,
		boolean own,
		/** First few replies, so a thread renders without a second round trip. */
		List<CommentResponse> replies) {
}
