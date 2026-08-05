package com.anvorax.video.repository;

import com.anvorax.common.model.ContentType;
import com.anvorax.video.entity.WatchHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WatchHistoryRepository extends JpaRepository<WatchHistory, UUID> {

	Optional<WatchHistory> findByUserIdAndContentTypeAndContentId(UUID userId, ContentType contentType,
			String contentId);

	Page<WatchHistory> findByUserIdOrderByLastWatchedAtDesc(UUID userId, Pageable pageable);

	Page<WatchHistory> findByUserIdAndContentTypeOrderByLastWatchedAtDesc(UUID userId, ContentType contentType,
			Pageable pageable);

	/** Items the viewer started but did not finish — the "continue watching" shelf. */
	@Query("""
			select w from WatchHistory w
			where w.userId = :userId and w.completed = false and w.positionSeconds > 10
			order by w.lastWatchedAt desc
			""")
	List<WatchHistory> findContinueWatching(@Param("userId") UUID userId, Pageable pageable);

	@Query("select w.contentId from WatchHistory w where w.userId = :userId and w.contentType = :contentType")
	List<String> findSeenContentIds(@Param("userId") UUID userId, @Param("contentType") ContentType contentType);

	void deleteByUserId(UUID userId);
}
