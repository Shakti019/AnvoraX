package com.anvorax.shorts.repository;

import com.anvorax.common.model.Visibility;
import com.anvorax.shorts.entity.Short;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ShortRepository extends MongoRepository<Short, String> {

	Page<Short> findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(String actorId, Pageable pageable);

	Page<Short> findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility visibility, Pageable pageable);

	Page<Short> findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(Collection<String> actorIds,
			Visibility visibility, Pageable pageable);

	Page<Short> findByHashtagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(String hashtag,
			Visibility visibility, Pageable pageable);

	Page<Short> findBySoundIdAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(String soundId, Visibility visibility,
			Pageable pageable);

	Page<Short> findByRemixOfIdAndDeletedFalseOrderByCreatedAtDesc(String remixOfId, Pageable pageable);

	List<Short> findByIdInAndDeletedFalse(Collection<String> ids);

	/**
	 * The ranked feed, excluding anything the viewer has already been served.
	 * Ordering is score-then-recency so a strong short keeps surfacing while a
	 * brand-new one still gets its first impressions.
	 */
	@Query("{ 'visibility': 'PUBLIC', 'deleted': false, '_id': { $nin: ?0 } }")
	Page<Short> findFeed(Collection<String> excludedIds, Pageable pageable);

	@Query("{ 'visibility': 'PUBLIC', 'deleted': false, 'createdAt': { $gte: ?0 } }")
	Page<Short> findTrending(java.time.Instant since, Pageable pageable);

	long countByAuthorActorIdAndDeletedFalse(String actorId);
}
