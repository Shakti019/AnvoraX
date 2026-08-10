package com.anvorax.chat.controller;

import com.anvorax.chat.dto.ChatEvent;
import com.anvorax.chat.dto.ChatMessageResponse;
import com.anvorax.chat.dto.SendMessageRequest;
import com.anvorax.chat.service.ChatService;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.identity.service.IdentityContextResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatSocketController {

	private final ChatService chatService;
	private final IdentityContextResolver identity;
	private final SimpMessagingTemplate messagingTemplate;

	@MessageMapping("/chat/{conversationId}/send")
	public void send(@DestinationVariable String conversationId, SendMessageRequest request) {
		ChatMessageResponse response = chatService.sendMessage(identity.require(), conversationId, request);
		messagingTemplate.convertAndSend("/topic/chat/" + conversationId, ChatEvent.message(conversationId, response));
	}

	@MessageMapping("/chat/{conversationId}/read")
	public void read(@DestinationVariable String conversationId) {
		chatService.markRead(identity.require(), conversationId);
	}

	/**
	 * A STOMP frame has no response, so without this a rejected send — blocked by
	 * moderation, sent to a conversation the caller left — would disappear: the
	 * sender's client would keep showing the message as delivered.
	 */
	@MessageExceptionHandler(BusinessException.class)
	@SendToUser(destinations = "/queue/errors", broadcast = false)
	public ChatEvent handleBusiness(BusinessException ex) {
		return ChatEvent.error(ex.getCode(), ex.getMessage());
	}

	@MessageExceptionHandler(Exception.class)
	@SendToUser(destinations = "/queue/errors", broadcast = false)
	public ChatEvent handleUnexpected(Exception ex) {
		log.error("Unhandled chat socket failure", ex);
		return ChatEvent.error("INTERNAL_ERROR", "An unexpected error occurred");
	}
}