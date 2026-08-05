package com.anvorax.chat.controller;

import com.anvorax.chat.dto.ChatEvent;
import com.anvorax.chat.dto.ChatMessageResponse;
import com.anvorax.chat.dto.SendMessageRequest;
import com.anvorax.chat.service.ChatService;
import com.anvorax.identity.service.IdentityContextResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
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
}