package com.anvorax.story.repository;

import com.anvorax.story.entity.StoryView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StoryViewRepository extends MongoRepository<StoryView, String> {

	Optional<StoryView> findByStoryIdAndViewerActorId(String storyId, String viewerActorId);

	Page<StoryView> findByStoryIdOrderByViewedAtDesc(String storyId, Pageable pageable);

	List<StoryView> findByViewerActorIdAndStoryIdIn(String viewerActorId, Collection<String> storyIds);

	void deleteByStoryId(String storyId);

	long countByStoryId(String storyId);
}
