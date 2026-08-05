package com.anvorax.chat.repository;

import com.anvorax.chat.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface ChatMessageRepository extends MongoRepository<ChatMessage, String> {

	Page<ChatMessage> findByConversationIdOrderByCreatedAtDesc(String conversationId, Pageable pageable);

	/** Messages before a cursor — how the client pages backwards through history. */
	Page<ChatMessage> findByConversationIdAndCreatedAtBeforeOrderByCreatedAtDesc(String conversationId,
			Instant before, Pageable pageable);

	@Query("{ 'conversationId': ?0, 'deleted': false, 'text': { $regex: ?1, $options: 'i' } }")
	Page<ChatMessage> search(String conversationId, String textRegex, Pageable pageable);

	@Query(value = "{ 'conversationId': ?0, 'createdAt': { $gt: ?1 }, 'author.actorId': { $ne: ?2 } }",
			count = true)
	long countUnread(String conversationId, Instant since, String viewerActorId);

	List<ChatMessage> findTop1ByConversationIdOrderByCreatedAtDesc(String conversationId);

	void deleteByConversationId(String conversationId);
}
