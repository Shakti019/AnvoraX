package com.anvorax.engagement.dto;

import com.anvorax.common.model.ContentType;

import java.time.Instant;
import java.util.UUID;

public record BookmarkResponse(UUID id, ContentType contentType, String contentId, String collectionName,
		Instant savedAt) {
}
