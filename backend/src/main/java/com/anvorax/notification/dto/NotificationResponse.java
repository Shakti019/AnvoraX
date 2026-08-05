package com.anvorax.notification.dto;

import com.anvorax.common.model.ContentType;
import com.anvorax.notification.entity.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
		UUID id,
		NotificationType type,
		String actorId,
		String actorHandle,
		boolean actorAnonymous,
		ContentType contentType,
		String contentId,
		String message,
		String targetUrl,
		int groupCount,
		boolean read,
		Instant createdAt) {
}
