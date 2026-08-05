package com.anvorax.chat.dto;

import com.anvorax.chat.entity.ConversationType;
import com.anvorax.common.dto.AuthorView;

import java.time.Instant;
import java.util.List;

public record ConversationResponse(
		String id,
		ConversationType type,
		String title,
		String avatarUrl,
		List<AuthorView> participants,
		boolean admin,
		String lastMessagePreview,
		String lastMessageActorId,
		Instant lastMessageAt,
		long unreadCount,
		boolean muted) {
}
