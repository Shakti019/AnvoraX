package com.anvorax.chat.service;

import com.anvorax.chat.dto.ChatMessageResponse;
import com.anvorax.chat.dto.ConversationResponse;
import com.anvorax.chat.dto.CreateConversationRequest;
import com.anvorax.chat.dto.SendMessageRequest;
import com.anvorax.chat.entity.ChatMessage;
import com.anvorax.chat.entity.Conversation;
import com.anvorax.chat.entity.ConversationType;
import com.anvorax.chat.repository.ChatMessageRepository;
import com.anvorax.chat.repository.ConversationRepository;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.service.AuditService;
import com.anvorax.common.storage.StorageService;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.identity.repository.AnonymousIdentityRepository;
import com.anvorax.identity.service.ActorResolver;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

	private final ConversationRepository conversationRepository;
	private final ChatMessageRepository chatMessageRepository;
	private final UserRepository userRepository;
	private final AnonymousIdentityRepository anonymousIdentityRepository;
	private final ActorResolver actorResolver;
	private final StorageService storageService;
	private final AuditService auditService;
	private final SimpMessagingTemplate messagingTemplate;

	@Transactional(readOnly = true)
	public Page<ConversationResponse> listConversations(IdentityContext viewer, Pageable pageable, String query) {
		Page<Conversation> conversations = query == null || query.isBlank()
				? conversationRepository.findByParticipantActorIdsContainingAndDeletedFalseOrderByLastMessageAtDesc(
						viewer.actorId().toString(), pageable)
				: conversationRepository.searchByTitle(viewer.actorId().toString(), query, pageable);
		return conversations.map(conversation -> toConversationResponse(viewer, conversation));
	}

	@Transactional(readOnly = true)
	public ConversationResponse getConversation(IdentityContext viewer, String conversationId) {
		Conversation conversation = requireConversation(conversationId);
		ensureParticipant(viewer, conversation);
		return toConversationResponse(viewer, conversation);
	}

	@Transactional
	public ConversationResponse createConversation(IdentityContext viewer, CreateConversationRequest request) {
		Set<String> participantActorIds = resolveParticipants(request.participantHandles());
		participantActorIds.add(viewer.actorId().toString());
		if (participantActorIds.size() < 2) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "CHAT_PARTICIPANTS_REQUIRED",
					"A conversation needs at least two participants");
		}
		Conversation conversation = Conversation.builder()
				.type(participantActorIds.size() == 2 ? ConversationType.DIRECT : ConversationType.GROUP)
				.title(request.title())
				.avatarKey(request.avatarKey())
				.participantActorIds(new ArrayList<>(participantActorIds))
				.participants(buildParticipants(participantActorIds))
				.adminActorIds(new ArrayList<>(Set.of(viewer.actorId().toString())))
				.directKey(participantActorIds.size() == 2 ? directKey(participantActorIds) : null)
				.lastReadAt(new LinkedHashMap<>(Map.of(viewer.actorId().toString(), Instant.now())))
				.build();
		Conversation saved = conversationRepository.save(conversation);
		auditService.record(viewer.userId(), "CHAT_CONVERSATION_CREATED", "Conversation", saved.getId(), null);
		return toConversationResponse(viewer, saved);
	}

	@Transactional(readOnly = true)
	public Page<ChatMessageResponse> listMessages(IdentityContext viewer, String conversationId, Instant before,
			Pageable pageable) {
		Conversation conversation = requireConversation(conversationId);
		ensureParticipant(viewer, conversation);
		Page<ChatMessage> messages = before == null
				? chatMessageRepository.findByConversationIdOrderByCreatedAtDesc(conversationId, pageable)
				: chatMessageRepository.findByConversationIdAndCreatedAtBeforeOrderByCreatedAtDesc(conversationId, before,
						pageable);
		return messages.map(message -> toMessageResponse(viewer, message));
	}

	@Transactional
	public ChatMessageResponse sendMessage(IdentityContext viewer, String conversationId, SendMessageRequest request) {
		Conversation conversation = requireConversation(conversationId);
		ensureParticipant(viewer, conversation);
		if ((request.text() == null || request.text().isBlank())
				&& (request.mediaKeys() == null || request.mediaKeys().isEmpty())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "CHAT_EMPTY_MESSAGE", "Message text or media is required");
		}
		ChatMessage message = ChatMessage.builder()
				.conversationId(conversationId)
				.author(com.anvorax.common.model.Author.from(viewer))
				.text(request.text())
				.media(toMediaItems(request.mediaKeys()))
				.replyToMessageId(request.replyToMessageId())
				.build();
		if (request.replyToMessageId() != null) {
			chatMessageRepository.findById(request.replyToMessageId())
					.map(ChatMessage::getText)
					.ifPresent(message::setReplyToPreview);
		}
		ChatMessage saved = chatMessageRepository.save(message);
		conversation.setLastMessageId(saved.getId());
		conversation.setLastMessagePreview(preview(saved.getText()));
		conversation.setLastMessageActorId(viewer.actorId().toString());
		conversation.setLastMessageAt(saved.getCreatedAt() != null ? saved.getCreatedAt() : Instant.now());
		conversation.getLastReadAt().put(viewer.actorId().toString(), Instant.now());
		conversationRepository.save(conversation);
		auditService.record(viewer.userId(), "CHAT_MESSAGE_SENT", "Conversation", conversationId, saved.getId());
		ChatMessageResponse response = toMessageResponse(viewer, saved);
		messagingTemplate.convertAndSend("/topic/chat/" + conversationId,
				com.anvorax.chat.dto.ChatEvent.message(conversationId, response));
		return response;
	}

	@Transactional
	public ConversationResponse markRead(IdentityContext viewer, String conversationId) {
		Conversation conversation = requireConversation(conversationId);
		ensureParticipant(viewer, conversation);
		conversation.getLastReadAt().put(viewer.actorId().toString(), Instant.now());
		Conversation saved = conversationRepository.save(conversation);
		messagingTemplate.convertAndSend("/topic/chat/" + conversationId,
				com.anvorax.chat.dto.ChatEvent.read(conversationId, viewer.actorId().toString()));
		return toConversationResponse(viewer, saved);
	}

	@Transactional(readOnly = true)
	public Page<ConversationResponse> searchConversations(IdentityContext viewer, String title, Pageable pageable) {
		return conversationRepository.searchByTitle(viewer.actorId().toString(), title, pageable)
				.map(conversation -> toConversationResponse(viewer, conversation));
	}

	private Conversation requireConversation(String conversationId) {
		return conversationRepository.findById(conversationId)
				.orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND",
						"Conversation not found"));
	}

	private void ensureParticipant(IdentityContext viewer, Conversation conversation) {
		if (!conversation.getParticipantActorIds().contains(viewer.actorId().toString())) {
			throw new BusinessException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "Conversation not found");
		}
	}

	private Set<String> resolveParticipants(Collection<String> handles) {
		Set<String> participantActorIds = new LinkedHashSet<>();
		for (String handle : handles) {
			if (handle == null || handle.isBlank()) {
				continue;
			}
			participantActorIds.add(resolveHandle(handle.trim()));
		}
		return participantActorIds;
	}

	private String resolveHandle(String handle) {
		return userRepository.findByUsernameIgnoreCase(handle)
				.map(user -> user.getId().toString())
				.or(() -> anonymousIdentityRepository.findByHandle(handle).map(identity -> identity.getId().toString()))
				.orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "UNKNOWN_PARTICIPANT",
						"No user or anonymous identity matches " + handle));
	}

	private List<Conversation.Participant> buildParticipants(Set<String> participantActorIds) {
		Instant now = Instant.now();
		return participantActorIds.stream()
				.map(actorId -> {
					UUID id = UUID.fromString(actorId);
					return actorResolver.describe(id).map(view -> Conversation.Participant.builder()
							.actorId(actorId)
							.handle(view.handle())
							.anonymous(view.mode() == IdentityMode.ANONYMOUS)
							.joinedAt(now)
							.build()).orElseGet(() -> Conversation.Participant.builder()
							.actorId(actorId)
							.handle(actorId)
							.joinedAt(now)
							.build());
				})
				.collect(Collectors.toList());
	}

	private ConversationResponse toConversationResponse(IdentityContext viewer, Conversation conversation) {
		String viewerActorId = viewer.actorId().toString();
		Instant since = conversation.getLastReadAt().get(viewerActorId);
		long unreadCount = since == null
				? chatMessageRepository.countUnread(conversation.getId(), Instant.EPOCH, viewerActorId)
				: chatMessageRepository.countUnread(conversation.getId(), since, viewerActorId);
		return new ConversationResponse(
				conversation.getId(),
				conversation.getType(),
				conversation.getTitle(),
				conversation.getAvatarKey() == null ? null : storageService.url(conversation.getAvatarKey()),
				conversation.getParticipants().stream()
						.map(participant -> actorResolver.describe(UUID.fromString(participant.getActorId()))
							.map(view -> new AuthorView(view.actorId().toString(), view.handle(), view.displayName(),
									view.avatarUrl(), view.mode() == IdentityMode.ANONYMOUS))
							.orElse(new AuthorView(participant.getActorId(), participant.getHandle(), participant.getHandle(),
								null, participant.isAnonymous())))
						.toList(),
				conversation.getAdminActorIds().contains(viewerActorId),
				conversation.getLastMessagePreview(),
				conversation.getLastMessageActorId(),
				conversation.getLastMessageAt(),
				unreadCount,
				conversation.getMutedActorIds().contains(viewerActorId));
	}

	private ChatMessageResponse toMessageResponse(IdentityContext viewer, ChatMessage message) {
		AuthorView author = AuthorView.from(message.getAuthor());
		return new ChatMessageResponse(
				message.getId(),
				message.getConversationId(),
				author,
				message.getText(),
				message.getMedia(),
				message.getReplyToMessageId(),
				message.getReplyToPreview(),
				message.getReactions(),
				message.getReadByActorIds(),
				message.isEdited(),
				message.isDeleted(),
				Objects.equals(message.getAuthor() == null ? null : message.getAuthor().getActorId(), viewer.actorId().toString()),
				message.getCreatedAt());
	}

	private List<MediaItem> toMediaItems(List<String> mediaKeys) {
		if (mediaKeys == null || mediaKeys.isEmpty()) {
			return List.of();
		}
		List<MediaItem> media = new ArrayList<>();
		for (String key : mediaKeys) {
			if (key == null || key.isBlank()) {
				continue;
			}
			media.add(MediaItem.builder().key(key).url(storageService.url(key)).kind(MediaItem.Kind.FILE).build());
		}
		return media;
	}

	private String directKey(Set<String> participantActorIds) {
		return participantActorIds.stream().sorted().collect(Collectors.joining("::"));
	}

	private String preview(String text) {
		if (text == null) {
			return null;
		}
		String trimmed = text.trim();
		return trimmed.length() <= 140 ? trimmed : trimmed.substring(0, 140);
	}
}