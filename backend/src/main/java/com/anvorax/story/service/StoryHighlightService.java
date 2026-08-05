package com.anvorax.story.service;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.Author;
import com.anvorax.common.storage.StorageService;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.story.dto.HighlightRequest;
import com.anvorax.story.dto.HighlightResponse;
import com.anvorax.story.dto.StoryResponse;
import com.anvorax.story.entity.Story;
import com.anvorax.story.entity.StoryHighlight;
import com.anvorax.story.repository.StoryHighlightRepository;
import com.anvorax.story.repository.StoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Highlights are the escape hatch from the 24-hour rule: adding a frame to one
 * stamps {@code highlightId} onto the story, which is exactly what the reaper
 * skips. Removing it from every highlight lets it expire normally again.
 */
@Service
@RequiredArgsConstructor
public class StoryHighlightService {

	private static final int MAX_FRAMES = 100;

	private final StoryHighlightRepository highlightRepository;
	private final StoryRepository storyRepository;
	private final StoryService storyService;
	private final AudienceService audienceService;
	private final StorageService storageService;

	public HighlightResponse create(IdentityContext identity, HighlightRequest request) {
		if (identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "ANONYMOUS_NOT_ALLOWED",
					"Highlights live on your public profile — switch identities first");
		}
		StoryHighlight highlight = StoryHighlight.builder()
				.author(Author.from(identity))
				.ownerActorId(identity.actorId().toString())
				.title(request.title())
				.coverKey(request.coverKey())
				.build();
		return toResponse(identity, highlightRepository.save(highlight), false);
	}

	public HighlightResponse update(IdentityContext identity, String highlightId, HighlightRequest request) {
		StoryHighlight highlight = requireOwned(identity, highlightId);
		highlight.setTitle(request.title());
		if (request.coverKey() != null) {
			highlight.setCoverKey(request.coverKey());
		}
		return toResponse(identity, highlightRepository.save(highlight), false);
	}

	public void delete(IdentityContext identity, String highlightId) {
		StoryHighlight highlight = requireOwned(identity, highlightId);
		highlight.setDeleted(true);
		highlightRepository.save(highlight);
		// The frames go back to being ordinary, expirable stories.
		highlight.getStoryIds().forEach(this::clearHighlightMark);
	}

	public HighlightResponse addStory(IdentityContext identity, String highlightId, String storyId) {
		StoryHighlight highlight = requireOwned(identity, highlightId);
		Story story = storyRepository.findById(storyId)
				.filter(candidate -> !candidate.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Story", storyId));
		audienceService.requireOwner(identity, story.getAuthor());
		if (highlight.getStoryIds().size() >= MAX_FRAMES) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "HIGHLIGHT_FULL",
					"A highlight holds at most " + MAX_FRAMES + " frames");
		}
		if (!highlight.getStoryIds().contains(storyId)) {
			highlight.getStoryIds().add(storyId);
			highlightRepository.save(highlight);
		}
		story.setHighlightId(highlightId);
		storyRepository.save(story);
		return toResponse(identity, highlight, true);
	}

	public HighlightResponse removeStory(IdentityContext identity, String highlightId, String storyId) {
		StoryHighlight highlight = requireOwned(identity, highlightId);
		highlight.getStoryIds().remove(storyId);
		highlightRepository.save(highlight);
		clearHighlightMark(storyId);
		return toResponse(identity, highlight, true);
	}

	public HighlightResponse get(IdentityContext identity, String highlightId) {
		StoryHighlight highlight = highlightRepository.findById(highlightId)
				.filter(candidate -> !candidate.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Highlight", highlightId));
		return toResponse(identity, highlight, true);
	}

	public List<HighlightResponse> byOwner(IdentityContext identity, String ownerActorId) {
		return highlightRepository.findByOwnerActorIdAndDeletedFalseOrderByCreatedAtDesc(ownerActorId).stream()
				.map(highlight -> toResponse(identity, highlight, false))
				.toList();
	}

	/** Only unmark the story if no other highlight still holds it. */
	private void clearHighlightMark(String storyId) {
		storyRepository.findById(storyId).ifPresent(story -> {
			boolean stillHeld = highlightRepository
					.findByOwnerActorIdAndDeletedFalseOrderByCreatedAtDesc(story.getAuthor().getActorId()).stream()
					.anyMatch(other -> other.getStoryIds().contains(storyId));
			if (!stillHeld) {
				story.setHighlightId(null);
				storyRepository.save(story);
			}
		});
	}

	private StoryHighlight requireOwned(IdentityContext identity, String highlightId) {
		StoryHighlight highlight = highlightRepository.findById(highlightId)
				.filter(candidate -> !candidate.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Highlight", highlightId));
		audienceService.requireOwner(identity, highlight.getAuthor());
		return highlight;
	}

	private HighlightResponse toResponse(IdentityContext identity, StoryHighlight highlight, boolean withFrames) {
		List<StoryResponse> frames = List.of();
		if (withFrames && !highlight.getStoryIds().isEmpty()) {
			var byId = storyRepository.findByIdInAndDeletedFalse(highlight.getStoryIds()).stream()
					.collect(java.util.stream.Collectors.toMap(Story::getId, story -> story, (a, b) -> a));
			frames = highlight.getStoryIds().stream()
					.map(byId::get)
					.filter(java.util.Objects::nonNull)
					.map(story -> storyService.toResponse(identity, story, true))
					.toList();
		}
		return new HighlightResponse(highlight.getId(), AuthorView.from(highlight.getAuthor()), highlight.getTitle(),
				highlight.getCoverKey() == null ? null : storageService.url(highlight.getCoverKey()),
				highlight.getStoryIds().size(), frames, highlight.getCreatedAt(),
				identity != null && identity.actorId().toString().equals(highlight.getOwnerActorId()));
	}
}
