package com.anvorax.video.repository;

import com.anvorax.common.model.Visibility;
import com.anvorax.video.entity.Video;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface VideoRepository extends MongoRepository<Video, String> {

	Page<Video> findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(String actorId, Pageable pageable);

	Page<Video> findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility visibility, Pageable pageable);

	Page<Video> findByCategoryAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(String category,
			Visibility visibility, Pageable pageable);

	Page<Video> findByTagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(String tag,
			Visibility visibility, Pageable pageable);

	Page<Video> findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(Collection<String> actorIds,
			Visibility visibility, Pageable pageable);

	List<Video> findByIdInAndDeletedFalse(Collection<String> ids);

	long countByAuthorActorIdAndDeletedFalse(String actorId);

	@Query("{ 'deleted': false, 'flagged': false, 'visibility': 'PUBLIC', 'createdAt': { $gte: ?0 } }")
	List<Video> findRecentPublic(Instant since, Pageable pageable);

	@Query("{ 'deleted': false, 'visibility': 'PUBLIC', $or: [ { 'title': { $regex: ?0, $options: 'i' } }, "
			+ "{ 'description': { $regex: ?0, $options: 'i' } }, { 'tags': { $regex: ?0, $options: 'i' } } ] }")
	Page<Video> search(String pattern, Pageable pageable);

	@Query(value = "{ 'deleted': false, 'visibility': 'PUBLIC' }", fields = "{ 'category': 1 }")
	List<Video> findAllCategories();
}
