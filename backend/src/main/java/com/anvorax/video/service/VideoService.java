package com.anvorax.video.service;

import com.anvorax.common.content.ContentIndex;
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
import com.anvorax.engagement.service.EngagementService.ViewerState;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.moderation.model.ModerationVerdict;
import com.anvorax.moderation.service.ModerationGate;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.profile.service.ProfileService;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.dto.CreateVideoRequest;
import com.anvorax.video.dto.UpdateVideoRequest;
import com.anvorax.video.dto.VideoResponse;
import com.anvorax.video.entity.Video;
import com.anvorax.video.entity.VideoStatus;
import com.anvorax.video.repository.PlaylistRepository;
import com.anvorax.video.repository.VideoRepository;
import com.anvorax.video.repository.WatchHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VideoService {

	private final VideoRepository videoRepository;
	private final PlaylistRepository playlistRepository;
	private final WatchHistoryRepository watchHistoryRepository;
	private final StorageService storageService;
	private final ModerationGate moderationGate;
	private final EngagementService engagementService;
	private final AudienceService audienceService;
	private final ProfileService profileService;
	private final FollowRepository followRepository;
	private final UserRepository userRepository;
	private final ContentIndex contentIndex;
	private final ApplicationEventPublisher events;

	public VideoResponse create(IdentityContext identity, CreateVideoRequest request) {
		if (!storageService.exists(request.videoKey())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "MEDIA_NOT_FOUND",
					"No uploaded file matches that key — upload the video first");
		}
		ModerationVerdict verdict = moderationGate.check(request.title(), request.description());

		Video video = Video.builder()
				.author(Author.from(identity))
				.title(request.title())
				.description(request.description())
				.videoKey(request.videoKey())
				.thumbnailKey(request.thumbnailKey())
				.duration(request.duration())
				.sizeBytes(request.sizeBytes())
				.category(normalizeCategory(request.category()))
				.tags(new ArrayList<>(normalizeTags(request.tags(), request.title(), request.description())))
				.keywords(new ArrayList<>(TextParser.keywords(request.title() + " " + request.description())))
				.status(VideoStatus.READY)
				.visibility(resolveVisibility(identity, request.visibility()))
				.membersOnly(Boolean.TRUE.equals(request.membersOnly()))
				.commentsEnabled(request.commentsEnabled() == null || request.commentsEnabled())
				.flagged(verdict.flagged())
				.moderationScore(verdict.score())
				.moderationReasons(new ArrayList<>(verdict.reasons()))
				.build();

		Video saved = videoRepository.save(video);
		if (identity.mode() == IdentityMode.PUBLIC) {
			profileService.recordContentPublished(identity.userId());
		}
		if (saved.getVisibility() == Visibility.PUBLIC || saved.getVisibility() == Visibility.FOLLOWERS) {
			events.publishEvent(new DomainEvents.ContentPublished(identity.actorId(), identity.displayHandle(),
					ContentType.VIDEO, saved.getId(), saved.getTitle(),
					identity.mode() == IdentityMode.ANONYMOUS));
		}
		return toResponse(identity, saved);
	}

	public VideoResponse update(IdentityContext identity, String videoId, UpdateVideoRequest request) {
		Video video = requireVideo(videoId);
		audienceService.requireOwner(identity, video.getAuthor());

		if (request.title() != null || request.description() != null) {
			ModerationVerdict verdict = moderationGate.check(request.title(), request.description());
			video.setFlagged(verdict.flagged());
			video.setModerationScore(verdict.score());
			video.setModerationReasons(new ArrayList<>(verdict.reasons()));
		}
		if (request.title() != null) {
			video.setTitle(request.title());
		}
		if (request.description() != null) {
			video.setDescription(request.description());
		}
		if (request.thumbnailKey() != null) {
			video.setThumbnailKey(request.thumbnailKey());
		}
		if (request.category() != null) {
			video.setCategory(normalizeCategory(request.category()));
		}
		if (request.tags() != null) {
			video.setTags(new ArrayList<>(normalizeTags(request.tags(), null, null)));
		}
		if (request.visibility() != null) {
			video.setVisibility(resolveVisibility(identity, request.visibility()));
		}
		if (request.membersOnly() != null) {
			video.setMembersOnly(request.membersOnly());
		}
		if (request.commentsEnabled() != null) {
			video.setCommentsEnabled(request.commentsEnabled());
		}
		video.setKeywords(new ArrayList<>(TextParser.keywords(video.getTitle() + " " + video.getDescription())));
		return toResponse(identity, videoRepository.save(video));
	}

	public void delete(IdentityContext identity, String videoId) {
		Video video = requireVideo(videoId);
		audienceService.requireOwner(identity, video.getAuthor());
		video.setDeleted(true);
		video.setStatus(VideoStatus.REMOVED);
		videoRepository.save(video);

		if (video.getVideoKey() != null) {
			storageService.delete(video.getVideoKey());
		}
		engagementService.purgeContent(ContentType.VIDEO, videoId);
		// Leave no dangling entries in other people's playlists.
		playlistRepository.findByVideoIdsContaining(videoId).forEach(playlist -> {
			playlist.getVideoIds().remove(videoId);
			playlistRepository.save(playlist);
		});
		if (video.getAuthor() != null && video.getAuthor().getMode() == IdentityMode.PUBLIC) {
			profileService.recordContentRemoved(identity.userId());
		}
	}

	public VideoResponse get(IdentityContext identity, String videoId) {
		Video video = requireVideo(videoId);
		audienceService.requireCanView(identity, video.getAuthor(), video.getVisibility());
		requireMembership(identity, video);
		return toResponse(identity, video);
	}

	/**
	 * Counted separately from {@link #get} so a page refresh or a metadata fetch
	 * does not inflate the number — the client calls this once playback starts.
	 */
	public void registerView(IdentityContext identity, String videoId) {
		Video video = requireVideo(videoId);
		audienceService.requireCanView(identity, video.getAuthor(), video.getVisibility());
		contentIndex.increment(ContentType.VIDEO, videoId, ContentIndex.VIEW_COUNT, 1);
		if (video.getAuthor() != null) {
			UUID ownerActorId = UUID.fromString(video.getAuthor().getActorId());
			events.publishEvent(new DomainEvents.ContentViewed(ownerActorId, ContentType.VIDEO, videoId,
					identity.actorId()));
			if (video.getAuthor().getMode() == IdentityMode.PUBLIC) {
				profileService.recordViews(ownerActorId, 1);
			}
		}
	}

	public PageResponse<VideoResponse> byAuthor(IdentityContext identity, String actorId, Pageable pageable) {
		return toPage(identity,
				videoRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId, pageable));
	}

	public PageResponse<VideoResponse> byUsername(IdentityContext identity, String username, Pageable pageable) {
		UUID authorId = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username))
				.getId();
		return byAuthor(identity, authorId.toString(), pageable);
	}

	public PageResponse<VideoResponse> explore(IdentityContext identity, Pageable pageable) {
		return toPage(identity,
				videoRepository.findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility.PUBLIC, pageable));
	}

	public PageResponse<VideoResponse> byCategory(IdentityContext identity, String category, Pageable pageable) {
		return toPage(identity, videoRepository.findByCategoryAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				normalizeCategory(category), Visibility.PUBLIC, pageable));
	}

	public PageResponse<VideoResponse> byTag(IdentityContext identity, String tag, Pageable pageable) {
		return toPage(identity, videoRepository.findByTagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				tag.toLowerCase(Locale.ROOT), Visibility.PUBLIC, pageable));
	}

	public PageResponse<VideoResponse> subscriptions(IdentityContext identity, Pageable pageable) {
		List<String> authors = audienceService.followingFeedAuthors(identity.userId()).stream()
				.map(UUID::toString)
				.toList();
		return toPage(identity, videoRepository.findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				authors, Visibility.PUBLIC, pageable));
	}

	public List<VideoResponse> byIds(IdentityContext identity, List<String> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		List<Video> videos = videoRepository.findByIdInAndDeletedFalse(ids);
		// Preserve the caller's ordering — recommendations depend on it.
		Map<String, Video> byId = videos.stream().collect(java.util.stream.Collectors.toMap(Video::getId, v -> v));
		return ids.stream().map(byId::get).filter(java.util.Objects::nonNull)
				.map(video -> toResponse(identity, video))
				.toList();
	}

	public Video requireVideo(String videoId) {
		return videoRepository.findById(videoId)
				.filter(video -> !video.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Video", videoId));
	}

	public PageResponse<VideoResponse> toPage(IdentityContext identity, Page<Video> page) {
		Map<String, ViewerState> states = identity == null
				? Map.of()
				: engagementService.viewerStates(identity.userId(), ContentType.VIDEO,
						page.getContent().stream().map(Video::getId).toList());
		return PageResponse.from(page.map(video -> toResponse(identity, video, states.get(video.getId()), null)));
	}

	public VideoResponse toResponse(IdentityContext identity, Video video) {
		ViewerState state = identity == null
				? null
				: engagementService.viewerStates(identity.userId(), ContentType.VIDEO, List.of(video.getId()))
						.get(video.getId());
		Integer resumeAt = identity == null ? null : watchHistoryRepository
				.findByUserIdAndContentTypeAndContentId(identity.userId(), ContentType.VIDEO, video.getId())
				.map(history -> history.isCompleted() ? null : history.getPositionSeconds())
				.orElse(null);
		return toResponse(identity, video, state, resumeAt);
	}

	VideoResponse toResponse(IdentityContext identity, Video video, ViewerState state, Integer resumeAt) {
		boolean liked = state != null && state.liked();
		return new VideoResponse(
				video.getId(),
				AuthorView.from(video.getAuthor()),
				video.getTitle(),
				video.getDescription(),
				storageService.url(video.getVideoKey()),
				video.getThumbnailKey() == null ? null : storageService.url(video.getThumbnailKey()),
				video.getDuration(),
				video.getCategory(),
				video.getTags(),
				video.getStatus(),
				video.getVisibility(),
				video.isMembersOnly(),
				video.isCommentsEnabled(),
				video.getViewCount(),
				video.getLikeCount(),
				video.getDislikeCount(),
				video.getCommentCount(),
				video.getBookmarkCount(),
				video.isFlagged(),
				video.getCreatedAt(),
				liked,
				state != null && state.reaction() != null && !liked,
				state != null && state.bookmarked(),
				identity != null && video.getAuthor() != null
						&& identity.actorId().toString().equals(video.getAuthor().getActorId()),
				resumeAt);
	}

	/** Members-only videos are visible to subscribers and to the creator. */
	private void requireMembership(IdentityContext identity, Video video) {
		if (!video.isMembersOnly() || video.getAuthor() == null) {
			return;
		}
		UUID creatorActorId = UUID.fromString(video.getAuthor().getActorId());
		if (audienceService.isOwn(identity, creatorActorId)) {
			return;
		}
		boolean subscribed = followRepository
				.findByFollowerIdAndFollowingId(identity.userId(), creatorActorId)
				.map(follow -> follow.isSubscribed())
				.orElse(false);
		if (!subscribed) {
			throw new BusinessException(HttpStatus.PAYMENT_REQUIRED, "MEMBERS_ONLY",
					"Subscribe to this creator to watch this video");
		}
	}

	private Visibility resolveVisibility(IdentityContext identity, Visibility requested) {
		Visibility visibility = requested == null ? Visibility.PUBLIC : requested;
		if (visibility == Visibility.FOLLOWERS && identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY",
					"Anonymous uploads cannot be limited to followers");
		}
		return visibility;
	}

	private String normalizeCategory(String category) {
		return category == null || category.isBlank() ? "general" : category.trim().toLowerCase(Locale.ROOT);
	}

	private List<String> normalizeTags(List<String> tags, String title, String description) {
		List<String> normalized = new ArrayList<>();
		if (tags != null) {
			tags.stream()
					.filter(tag -> tag != null && !tag.isBlank())
					.map(tag -> tag.trim().toLowerCase(Locale.ROOT).replace("#", ""))
					.distinct()
					.limit(20)
					.forEach(normalized::add);
		}
		// Hashtags written into the title or description count as tags too.
		if (title != null) {
			TextParser.hashtags(title).forEach(tag -> addIfAbsent(normalized, tag));
		}
		if (description != null) {
			TextParser.hashtags(description).forEach(tag -> addIfAbsent(normalized, tag));
		}
		return normalized;
	}

	private void addIfAbsent(List<String> tags, String tag) {
		if (tags.size() < 20 && !tags.contains(tag)) {
			tags.add(tag);
		}
	}
}
