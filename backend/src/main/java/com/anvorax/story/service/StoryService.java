package com.anvorax.story.service;

import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.content.MediaAssembler;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.ContentType;
import com.anvorax.common.model.Visibility;
import com.anvorax.common.storage.StorageService;
import com.anvorax.common.util.TextParser;
import com.anvorax.engagement.service.EngagementService;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.moderation.model.ModerationVerdict;
import com.anvorax.moderation.service.ModerationGate;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.story.dto.CreateStoryRequest;
import com.anvorax.story.dto.StoryReelResponse;
import com.anvorax.story.dto.StoryResponse;
import com.anvorax.story.dto.StoryViewerResponse;
import com.anvorax.story.entity.Story;
import com.anvorax.story.entity.StoryView;
import com.anvorax.story.repository.StoryHighlightRepository;
import com.anvorax.story.repository.StoryRepository;
import com.anvorax.story.repository.StoryViewRepository;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StoryService {

	private final StoryRepository storyRepository;
	private final StoryViewRepository storyViewRepository;
	private final StoryHighlightRepository highlightRepository;
	private final MediaAssembler mediaAssembler;
	private final StorageService storageService;
	private final ModerationGate moderationGate;
	private final EngagementService engagementService;
	private final AudienceService audienceService;
	private final FollowRepository followRepository;
	private final UserRepository userRepository;
	private final ContentIndex contentIndex;
	private final ApplicationEventPublisher events;

	public StoryResponse create(IdentityContext identity, CreateStoryRequest request) {
		boolean hasMedia = request.mediaKey() != null && !request.mediaKey().isBlank();
		if (!hasMedia && (request.caption() == null || request.caption().isBlank())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_STORY",
					"A story needs either media or text");
		}
		if (hasMedia && !storageService.exists(request.mediaKey())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "MEDIA_NOT_FOUND",
					"No uploaded file matches that key");
		}
		if (Boolean.TRUE.equals(request.closeFriendsOnly()) && identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY",
					"Close-friends stories require your public identity");
		}
		ModerationVerdict verdict = moderationGate.check(request.caption());

		Story story = Story.builder()
				.author(Author.from(identity))
				.caption(request.caption())
				.media(hasMedia ? mediaAssembler.fromKey(request.mediaKey()) : null)
				.linkUrl(request.linkUrl())
				.linkLabel(request.linkLabel())
				.backgroundColor(request.backgroundColor())
				.visibility(request.visibility() == null ? Visibility.PUBLIC : request.visibility())
				.closeFriendsOnly(Boolean.TRUE.equals(request.closeFriendsOnly()))
				.allowReplies(request.allowReplies() == null || request.allowReplies())
				.expiresAt(Instant.now().plus(Story.LIFETIME_HOURS, ChronoUnit.HOURS))
				.flagged(verdict.flagged())
				.moderationScore(verdict.score())
				.moderationReasons(new ArrayList<>(verdict.reasons()))
				.build();

		Story saved = storyRepository.save(story);
		events.publishEvent(new DomainEvents.ContentPublished(identity.actorId(), identity.displayHandle(),
				ContentType.STORY, saved.getId(), TextParser.excerpt(saved.getCaption(), 60),
				identity.mode() == IdentityMode.ANONYMOUS));
		return toResponse(identity, saved, true);
	}

	public void delete(IdentityContext identity, String storyId) {
		Story story = requireStory(storyId);
		audienceService.requireOwner(identity, story.getAuthor());
		story.setDeleted(true);
		storyRepository.save(story);
		storyViewRepository.deleteByStoryId(storyId);
		engagementService.purgeContent(ContentType.STORY, storyId);
	}

	public StoryResponse get(IdentityContext identity, String storyId) {
		Story story = requireStory(storyId);
		requireAudience(identity, story);
		return toResponse(identity, story, hasSeen(identity, storyId));
	}

	/**
	 * The story bar: one ring per author, each holding that author's live frames in
	 * playback order, unseen rings first.
	 */
	public List<StoryReelResponse> reels(IdentityContext identity) {
		List<String> authors = new ArrayList<>(audienceService.followingFeedAuthors(identity.userId()).stream()
				.map(UUID::toString)
				.toList());
		List<Story> live = storyRepository.findActiveByAuthors(authors, Instant.now()).stream()
				.filter(story -> visibleTo(identity, story))
				.sorted(Comparator.comparing(Story::getCreatedAt))
				.toList();
		if (live.isEmpty()) {
			return List.of();
		}

		Set<String> seen = seenIds(identity, live.stream().map(Story::getId).toList());
		Map<String, List<Story>> grouped = new LinkedHashMap<>();
		live.forEach(story -> grouped.computeIfAbsent(story.getAuthor().getActorId(), key -> new ArrayList<>())
				.add(story));

		return grouped.values().stream()
				.map(frames -> {
					List<StoryResponse> responses = frames.stream()
							.map(story -> toResponse(identity, story, seen.contains(story.getId())))
							.toList();
					return new StoryReelResponse(AuthorView.from(frames.get(0).getAuthor()), responses,
							responses.stream().allMatch(StoryResponse::seen),
							frames.get(frames.size() - 1).getCreatedAt());
				})
				// Unseen rings first, then most recent — the order the bar is meant to be read in.
				.sorted(Comparator.comparing(StoryReelResponse::allSeen)
						.thenComparing(StoryReelResponse::latestAt, Comparator.reverseOrder()))
				.toList();
	}

	public StoryReelResponse reelFor(IdentityContext identity, String username) {
		UUID authorId = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username))
				.getId();
		List<Story> frames = storyRepository.findActiveByAuthor(authorId.toString(), Instant.now()).stream()
				.filter(story -> visibleTo(identity, story))
				.sorted(Comparator.comparing(Story::getCreatedAt))
				.toList();
		if (frames.isEmpty()) {
			return new StoryReelResponse(null, List.of(), true, null);
		}
		Set<String> seen = seenIds(identity, frames.stream().map(Story::getId).toList());
		List<StoryResponse> responses = frames.stream()
				.map(story -> toResponse(identity, story, seen.contains(story.getId())))
				.toList();
		return new StoryReelResponse(AuthorView.from(frames.get(0).getAuthor()), responses,
				responses.stream().allMatch(StoryResponse::seen),
				frames.get(frames.size() - 1).getCreatedAt());
	}

	public List<StoryResponse> mine(IdentityContext identity) {
		return storyRepository.findActiveByAuthor(identity.actorId().toString(), Instant.now()).stream()
				.sorted(Comparator.comparing(Story::getCreatedAt))
				.map(story -> toResponse(identity, story, true))
				.toList();
	}

	/**
	 * Records that the caller watched a frame. Idempotent — re-watching does not
	 * inflate the count, because "seen by 40 people" must mean forty people.
	 */
	public void markSeen(IdentityContext identity, String storyId, String reaction) {
		Story story = requireStory(storyId);
		requireAudience(identity, story);
		if (audienceService.isOwn(identity, UUID.fromString(story.getAuthor().getActorId()))) {
			return;
		}
		String viewerActorId = identity.actorId().toString();
		var existing = storyViewRepository.findByStoryIdAndViewerActorId(storyId, viewerActorId);
		if (existing.isPresent()) {
			if (reaction != null) {
				existing.get().setReaction(reaction);
				storyViewRepository.save(existing.get());
			}
			return;
		}
		try {
			storyViewRepository.save(StoryView.builder()
					.storyId(storyId)
					.viewerActorId(viewerActorId)
					.viewerHandle(identity.displayHandle())
					.anonymousViewer(identity.mode() == IdentityMode.ANONYMOUS)
					.viewedAt(Instant.now())
					.reaction(reaction)
					.build());
		} catch (DuplicateKeyException ex) {
			// Two taps raced; the unique index already holds the one row we wanted.
			return;
		}
		contentIndex.increment(ContentType.STORY, storyId, ContentIndex.VIEW_COUNT, 1);
		events.publishEvent(new DomainEvents.ContentViewed(UUID.fromString(story.getAuthor().getActorId()),
				ContentType.STORY, storyId, identity.actorId()));
	}

	/** Only the author may see who watched. */
	public PageResponse<StoryViewerResponse> viewers(IdentityContext identity, String storyId, Pageable pageable) {
		Story story = requireStory(storyId);
		audienceService.requireOwner(identity, story.getAuthor());
		return PageResponse.from(storyViewRepository.findByStoryIdOrderByViewedAtDesc(storyId, pageable)
				.map(view -> new StoryViewerResponse(view.getViewerActorId(), view.getViewerHandle(),
						view.isAnonymousViewer(), view.getViewedAt(), view.getReaction())));
	}

	/** Reaping is explicit rather than a TTL index — see {@link Story}. */
	public int reapExpired(int batchSize) {
		List<Story> expired = storyRepository.findReapable(Instant.now(),
				org.springframework.data.domain.PageRequest.of(0, batchSize));
		expired.forEach(story -> {
			story.setDeleted(true);
			storyRepository.save(story);
			storyViewRepository.deleteByStoryId(story.getId());
			if (story.getMedia() != null && story.getMedia().getKey() != null) {
				storageService.delete(story.getMedia().getKey());
			}
		});
		return expired.size();
	}

	Story requireStory(String storyId) {
		Story story = storyRepository.findById(storyId)
				.filter(candidate -> !candidate.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Story", storyId));
		if (story.isExpired()) {
			throw ResourceNotFoundException.of("Story", storyId);
		}
		return story;
	}

	StoryResponse toResponse(IdentityContext identity, Story story, boolean seen) {
		boolean liked = identity != null && engagementService
				.viewerStates(identity.userId(), ContentType.STORY, List.of(story.getId()))
				.getOrDefault(story.getId(), new EngagementService.ViewerState(null, false))
				.liked();
		if (story.getMedia() != null) {
			story.getMedia().setUrl(storageService.url(story.getMedia().getKey()));
		}
		return new StoryResponse(
				story.getId(),
				AuthorView.from(story.getAuthor()),
				story.getCaption(),
				story.getMedia(),
				story.getLinkUrl(),
				story.getLinkLabel(),
				story.getBackgroundColor(),
				story.getVisibility(),
				story.isCloseFriendsOnly(),
				story.isAllowReplies(),
				story.getCreatedAt(),
				story.getExpiresAt(),
				story.getHighlightId(),
				story.getViewCount(),
				story.getLikeCount(),
				story.getReplyCount(),
				seen,
				liked,
				identity != null && story.getAuthor() != null
						&& identity.actorId().toString().equals(story.getAuthor().getActorId()));
	}

	private void requireAudience(IdentityContext identity, Story story) {
		if (!visibleTo(identity, story)) {
			throw ResourceNotFoundException.of("Story", story.getId());
		}
	}

	private boolean visibleTo(IdentityContext identity, Story story) {
		if (!audienceService.canView(identity, story.getAuthor(), story.getVisibility())) {
			return false;
		}
		if (!story.isCloseFriendsOnly()) {
			return true;
		}
		UUID authorActorId = UUID.fromString(story.getAuthor().getActorId());
		return audienceService.isOwn(identity, authorActorId)
				|| followRepository.isCloseFriend(authorActorId, identity.userId());
	}

	private boolean hasSeen(IdentityContext identity, String storyId) {
		return storyViewRepository.findByStoryIdAndViewerActorId(storyId, identity.actorId().toString()).isPresent();
	}

	/** One query for a whole reel's seen-state rather than one per frame. */
	private Set<String> seenIds(IdentityContext identity, List<String> storyIds) {
		if (storyIds.isEmpty()) {
			return Set.of();
		}
		Set<String> seen = new HashSet<>();
		storyViewRepository.findByViewerActorIdAndStoryIdIn(identity.actorId().toString(), storyIds)
				.forEach(view -> seen.add(view.getStoryId()));
		return seen;
	}
}
