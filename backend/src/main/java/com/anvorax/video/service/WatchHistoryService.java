package com.anvorax.video.service;

import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.model.ContentType;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.video.dto.WatchHistoryResponse;
import com.anvorax.video.dto.WatchProgressRequest;
import com.anvorax.video.entity.WatchHistory;
import com.anvorax.video.repository.VideoRepository;
import com.anvorax.video.repository.WatchHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WatchHistoryService {

	/** Past this fraction of a video, it counts as watched. */
	private static final double COMPLETION_RATIO = 0.9;

	private final WatchHistoryRepository watchHistoryRepository;
	private final VideoRepository videoRepository;
	private final VideoService videoService;
	private final ContentIndex contentIndex;

	@Transactional
	public void recordProgress(IdentityContext identity, ContentType contentType, String contentId,
			WatchProgressRequest request) {
		UUID userId = identity.userId();
		WatchHistory history = watchHistoryRepository
				.findByUserIdAndContentTypeAndContentId(userId, contentType, contentId)
				.orElseGet(() -> WatchHistory.builder()
						.userId(userId)
						.contentType(contentType)
						.contentId(contentId)
						.watchCount(0)
						.build());

		boolean restarted = request.positionSeconds() < history.getPositionSeconds();
		history.setPositionSeconds(request.positionSeconds());
		if (request.durationSeconds() > 0) {
			history.setDurationSeconds(request.durationSeconds());
		}
		if (history.getWatchCount() == 0 || restarted) {
			history.setWatchCount(history.getWatchCount() + 1);
		}
		history.setCompleted(history.getDurationSeconds() > 0
				&& request.positionSeconds() >= history.getDurationSeconds() * COMPLETION_RATIO);
		history.setLastWatchedAt(Instant.now());
		watchHistoryRepository.save(history);

		if (request.watchedSeconds() > 0 && contentType == ContentType.VIDEO) {
			contentIndex.increment(contentType, contentId, "watchTimeSeconds", request.watchedSeconds());
		}
	}

	@Transactional(readOnly = true)
	public PageResponse<WatchHistoryResponse> history(IdentityContext identity, ContentType contentType,
			Pageable pageable) {
		var page = contentType == null
				? watchHistoryRepository.findByUserIdOrderByLastWatchedAtDesc(identity.userId(), pageable)
				: watchHistoryRepository.findByUserIdAndContentTypeOrderByLastWatchedAtDesc(identity.userId(),
						contentType, pageable);
		return PageResponse.from(page.map(history -> toResponse(identity, history)));
	}

	@Transactional(readOnly = true)
	public List<WatchHistoryResponse> continueWatching(IdentityContext identity, Pageable pageable) {
		return watchHistoryRepository.findContinueWatching(identity.userId(), pageable).stream()
				.map(history -> toResponse(identity, history))
				.toList();
	}

	@Transactional
	public void clear(IdentityContext identity) {
		watchHistoryRepository.deleteByUserId(identity.userId());
	}

	@Transactional(readOnly = true)
	public List<String> seenContentIds(UUID userId, ContentType contentType) {
		return watchHistoryRepository.findSeenContentIds(userId, contentType);
	}

	private WatchHistoryResponse toResponse(IdentityContext identity, WatchHistory history) {
		var video = history.getContentType() == ContentType.VIDEO
				? videoRepository.findById(history.getContentId())
						.filter(v -> !v.isDeleted())
						.map(v -> videoService.toResponse(identity, v, null, history.getPositionSeconds()))
						.orElse(null)
				: null;
		return new WatchHistoryResponse(history.getContentType(), history.getContentId(),
				history.getPositionSeconds(), history.getDurationSeconds(), history.isCompleted(),
				history.getLastWatchedAt(), video);
	}
}
