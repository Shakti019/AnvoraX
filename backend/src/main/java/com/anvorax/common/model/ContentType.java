package com.anvorax.common.model;

/**
 * Every piece of user-generated content in AnvoraX. Used by the cross-cutting
 * modules (engagement, comment, moderation, notification, search) so they can
 * reference any content without depending on the owning module.
 */
public enum ContentType {

	VIDEO,
	SHORT,
	POST,
	COMMENT,
	STORY,
	CHAT_MESSAGE,
	USER
}
