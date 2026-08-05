package com.anvorax.chat.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param participantHandles usernames (or anonymous handles) to open the thread with
 * @param title required for a group, ignored for a direct thread
 */
public record CreateConversationRequest(@NotEmpty List<String> participantHandles, @Size(max = 80) String title,
		String avatarKey) {
}
