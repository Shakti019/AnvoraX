package com.anvorax.chat.dto;

/**
 * Frames pushed over the socket. {@code type} lets one subscription carry every
 * kind of live update, so the client opens exactly one connection.
 */
public record ChatEvent(String type, String conversationId, Object payload) {

	public static ChatEvent message(String conversationId, ChatMessageResponse message) {
		return new ChatEvent("MESSAGE", conversationId, message);
	}

	public static ChatEvent updated(String conversationId, ChatMessageResponse message) {
		return new ChatEvent("MESSAGE_UPDATED", conversationId, message);
	}

	public static ChatEvent deleted(String conversationId, String messageId) {
		return new ChatEvent("MESSAGE_DELETED", conversationId, messageId);
	}

	public static ChatEvent typing(String conversationId, String actorHandle) {
		return new ChatEvent("TYPING", conversationId, actorHandle);
	}

	public static ChatEvent read(String conversationId, String actorId) {
		return new ChatEvent("READ", conversationId, actorId);
	}

	/** Sent back to the originating session only; a failed send is nobody else's business. */
	public static ChatEvent error(String code, String message) {
		return new ChatEvent("ERROR", null, new ErrorPayload(code, message));
	}

	public record ErrorPayload(String code, String message) {
	}
}
