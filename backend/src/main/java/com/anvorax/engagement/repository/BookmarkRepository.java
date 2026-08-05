package com.anvorax.engagement.repository;

import com.anvorax.common.model.ContentType;
import com.anvorax.engagement.entity.Bookmark;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookmarkRepository extends JpaRepository<Bookmark, UUID> {

	Optional<Bookmark> findByUserIdAndContentTypeAndContentId(UUID userId, ContentType contentType, String contentId);

	Page<Bookmark> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

	Page<Bookmark> findByUserIdAndContentTypeOrderByCreatedAtDesc(UUID userId, ContentType contentType,
			Pageable pageable);

	@Query("""
			select b.contentId from Bookmark b
			where b.userId = :userId and b.contentType = :contentType and b.contentId in :contentIds
			""")
	List<String> findBookmarkedIds(@Param("userId") UUID userId, @Param("contentType") ContentType contentType,
			@Param("contentIds") Collection<String> contentIds);

	@Query("select distinct b.collectionName from Bookmark b where b.userId = :userId")
	List<String> findCollections(@Param("userId") UUID userId);
}
