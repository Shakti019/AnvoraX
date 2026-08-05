package com.anvorax.story.repository;

import com.anvorax.story.entity.Story;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface StoryRepository extends MongoRepository<Story, String> {

	/** One author's still-live frames, oldest first — that is playback order. */
	@Query("{ 'author.actorId': ?0, 'deleted': false, 'expiresAt': { $gt: ?1 } }")
	List<Story> findActiveByAuthor(String actorId, Instant now);

	/** The story bar: every live frame from the people the viewer follows. */
	@Query("{ 'author.actorId': { $in: ?0 }, 'deleted': false, 'expiresAt': { $gt: ?1 } }")
	List<Story> findActiveByAuthors(Collection<String> actorIds, Instant now);

	List<Story> findByHighlightIdAndDeletedFalseOrderByCreatedAtAsc(String highlightId);

	List<Story> findByIdInAndDeletedFalse(Collection<String> ids);

	@Query("{ 'deleted': false, 'expiresAt': { $lte: ?0 }, 'highlightId': null }")
	List<Story> findReapable(Instant cutoff, Pageable pageable);

	long countByAuthorActorIdAndDeletedFalse(String actorId);
}
