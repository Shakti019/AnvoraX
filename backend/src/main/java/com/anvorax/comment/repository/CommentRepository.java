package com.anvorax.comment.repository;

import com.anvorax.comment.entity.Comment;
import com.anvorax.common.model.ContentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CommentRepository extends MongoRepository<Comment, String> {

	Page<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNullAndDeletedFalse(
			ContentType targetType, String targetId, Pageable pageable);

	List<Comment> findByRootCommentIdAndDeletedFalseOrderByCreatedAtAsc(String rootCommentId);

	Page<Comment> findByParentCommentIdAndDeletedFalseOrderByCreatedAtAsc(String parentCommentId, Pageable pageable);

	Page<Comment> findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(String actorId, Pageable pageable);

	long countByAuthorActorIdAndDeletedFalse(String actorId);

	List<Comment> findTop3ByRootCommentIdAndDeletedFalseAndParentCommentIdNotNullOrderByCreatedAtAsc(
			String rootCommentId);

	long countByTargetTypeAndTargetIdAndDeletedFalse(ContentType targetType, String targetId);

	List<Comment> findByTargetTypeAndTargetIdAndPinnedTrueAndDeletedFalse(ContentType targetType, String targetId);
}
