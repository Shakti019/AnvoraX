package com.anvorax.engagement.repository;

import com.anvorax.common.model.ContentType;
import com.anvorax.engagement.entity.Reaction;
import com.anvorax.engagement.entity.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReactionRepository extends JpaRepository<Reaction, UUID> {

	Optional<Reaction> findByActorIdAndContentTypeAndContentId(UUID actorId, ContentType contentType,
			String contentId);

	long countByContentTypeAndContentIdAndType(ContentType contentType, String contentId, ReactionType type);

	/**
	 * Batch lookup for feed rendering — one query for a whole page instead of
	 * one per card.
	 */
	@Query("""
			select r from Reaction r
			where r.ownerUserId = :userId and r.contentType = :contentType and r.contentId in :contentIds
			""")
	List<Reaction> findOwnReactions(@Param("userId") UUID userId, @Param("contentType") ContentType contentType,
			@Param("contentIds") Collection<String> contentIds);

	@Query("""
			select r.contentId from Reaction r
			where r.ownerUserId = :userId and r.contentType = :contentType and r.type = :type
			order by r.createdAt desc
			""")
	List<String> findLikedContentIds(@Param("userId") UUID userId, @Param("contentType") ContentType contentType,
			@Param("type") ReactionType type);

	void deleteByContentTypeAndContentId(ContentType contentType, String contentId);
}
