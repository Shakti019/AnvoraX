package com.anvorax.chat.repository;

import com.anvorax.chat.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends MongoRepository<Conversation, String> {

	Page<Conversation> findByParticipantActorIdsContainingAndDeletedFalseOrderByLastMessageAtDesc(String actorId,
			Pageable pageable);

	Optional<Conversation> findByDirectKey(String directKey);

	@Query("{ 'participantActorIds': ?0, 'deleted': false, 'title': { $regex: ?1, $options: 'i' } }")
	Page<Conversation> searchByTitle(String actorId, String titleRegex, Pageable pageable);

	List<Conversation> findByParticipantActorIdsContainingAndDeletedFalse(String actorId);
}
