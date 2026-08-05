package com.anvorax.chat.controller;

import com.anvorax.chat.dto.ChatMessageResponse;
import com.anvorax.chat.dto.ConversationResponse;
import com.anvorax.chat.dto.CreateConversationRequest;
import com.anvorax.chat.dto.SendMessageRequest;
import com.anvorax.chat.service.ChatService;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.identity.service.IdentityContextResolver;
import com.anvorax.security.AnvoraXUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Conversations, messages and live delivery")
public class ChatController {

	private final ChatService chatService;
	private final IdentityContextResolver identity;

	@GetMapping("/conversations")
	@Operation(summary = "List the caller's conversations")
	public ResponseEntity<ApiResponse<Page<ConversationResponse>>> conversations(
			@AuthenticationPrincipal AnvoraXUserDetails principal,
			@RequestParam(required = false) String query,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.listConversations(identity.require(), pageable(page, size), query)));
	}

	@PostMapping("/conversations")
	@Operation(summary = "Start a new conversation")
	public ResponseEntity<ApiResponse<ConversationResponse>> createConversation(@Valid @RequestBody CreateConversationRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.createConversation(identity.require(), request), "Conversation created"));
	}

	@GetMapping("/conversations/{conversationId}")
	@Operation(summary = "Conversation details")
	public ResponseEntity<ApiResponse<ConversationResponse>> conversation(@PathVariable String conversationId) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.getConversation(identity.require(), conversationId)));
	}

	@GetMapping("/conversations/{conversationId}/messages")
	@Operation(summary = "Page through a conversation history")
	public ResponseEntity<ApiResponse<Page<ChatMessageResponse>>> messages(@PathVariable String conversationId,
			@RequestParam(required = false) Instant before,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.listMessages(identity.require(), conversationId, before, pageable(page, size))));
	}

	@PostMapping("/conversations/{conversationId}/messages")
	@Operation(summary = "Send a new message")
	public ResponseEntity<ApiResponse<ChatMessageResponse>> send(@PathVariable String conversationId,
			@Valid @RequestBody SendMessageRequest request) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.sendMessage(identity.require(), conversationId, request), "Message sent"));
	}

	@PostMapping("/conversations/{conversationId}/read")
	@Operation(summary = "Mark a conversation as read")
	public ResponseEntity<ApiResponse<ConversationResponse>> markRead(@PathVariable String conversationId) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.markRead(identity.require(), conversationId), "Read receipt recorded"));
	}

	@GetMapping("/search")
	@Operation(summary = "Search a caller's direct conversations")
	public ResponseEntity<ApiResponse<Page<ConversationResponse>>> search(@RequestParam String query,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(ApiResponse.ok(chatService.searchConversations(identity.require(), query, pageable(page, size))));
	}

	private Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
	}
}