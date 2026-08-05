package com.anvorax.chat.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.MediaItem;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ChatMessageResponse(
		String id,
		String conversationId,
		AuthorView author,
		String text,
		List<MediaItem> media,
		String replyToMessageId,
		String replyToPreview,
		Map<String, List<String>> reactions,
		List<String> readByActorIds,
		boolean edited,
		boolean deleted,
		boolean own,
		Instant createdAt) {
}
