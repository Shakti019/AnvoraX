package com.anvorax.story.repository;

import com.anvorax.story.entity.StoryHighlight;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface StoryHighlightRepository extends MongoRepository<StoryHighlight, String> {

	List<StoryHighlight> findByOwnerActorIdAndDeletedFalseOrderByCreatedAtDesc(String ownerActorId);
}
