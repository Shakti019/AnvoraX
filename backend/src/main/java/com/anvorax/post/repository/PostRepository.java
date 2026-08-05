package com.anvorax.post.repository;

import com.anvorax.common.model.Visibility;
import com.anvorax.post.entity.Post;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface PostRepository extends MongoRepository<Post, String> {

	Page<Post> findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(String actorId, Pageable pageable);

	Page<Post> findByAuthorActorIdInAndDeletedFalseAndVisibilityInOrderByCreatedAtDesc(
			Collection<String> actorIds, Collection<Visibility> visibilities, Pageable pageable);

	Page<Post> findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility visibility, Pageable pageable);

	Page<Post> findByHashtagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
			String hashtag, Visibility visibility, Pageable pageable);

	Page<Post> findByCommunityIdAndDeletedFalseOrderByCreatedAtDesc(String communityId, Pageable pageable);

	Page<Post> findByChannelIdAndDeletedFalseOrderByCreatedAtDesc(String channelId, Pageable pageable);

	List<Post> findByRootIdAndDeletedFalseOrderByCreatedAtAsc(String rootId);

	Page<Post> findByMentionsContainingAndDeletedFalseOrderByCreatedAtDesc(String username, Pageable pageable);

	long countByAuthorActorIdAndDeletedFalse(String actorId);

	/** Candidate pool for trending and recommendations. */
	@Query("{ 'deleted': false, 'flagged': false, 'visibility': 'PUBLIC', 'createdAt': { $gte: ?0 } }")
	List<Post> findRecentPublic(Instant since, Pageable pageable);

	@Query("{ 'deleted': false, 'visibility': 'PUBLIC', $or: [ { 'text': { $regex: ?0, $options: 'i' } }, "
			+ "{ 'hashtags': { $regex: ?0, $options: 'i' } } ] }")
	Page<Post> search(String pattern, Pageable pageable);
}
