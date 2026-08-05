package com.anvorax.notification.dto;

public record NotificationPreferenceResponse(boolean followers, boolean uploads, boolean reactions, boolean comments,
		boolean mentions, boolean chatMessages, boolean emailDigest) {
}
