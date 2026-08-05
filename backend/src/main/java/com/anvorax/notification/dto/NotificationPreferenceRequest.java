package com.anvorax.notification.dto;

/** Every field is nullable: an omitted switch is left as-is. */
public record NotificationPreferenceRequest(Boolean followers, Boolean uploads, Boolean reactions, Boolean comments,
		Boolean mentions, Boolean chatMessages, Boolean emailDigest) {
}
