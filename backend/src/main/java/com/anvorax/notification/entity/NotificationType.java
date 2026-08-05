package com.anvorax.notification.entity;

/**
 * Why a notification exists. Kept as an enum rather than free text so the client
 * can pick an icon and a copy template per kind without parsing a message.
 */
public enum NotificationType {

	NEW_FOLLOWER,
	NEW_SUBSCRIBER,
	CONTENT_PUBLISHED,
	REACTION,
	COMMENT,
	COMMENT_REPLY,
	MENTION,
	CHAT_MESSAGE,
	COMMUNITY_INVITE,
	MODERATION_ACTION,
	SYSTEM
}
