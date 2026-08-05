package com.anvorax.shorts.service;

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
import com.anvorax.profile.service.AudienceService;
import com.anvorax.profile.service.ProfileService;
import com.anvorax.shorts.dto.CreateShortRequest;
import com.anvorax.shorts.dto.ShortResponse;
import com.anvorax.shorts.dto.ShortViewRequest;
import com.anvorax.shorts.dto.UpdateShortRequest;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.service.WatchHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShortService {

	/** How far back the "trending" window looks. */
	private static final int TRENDING_WINDOW_HOURS = 48;

	private final ShortRepository shortRepository;
	private final StorageService storageService;
	private final ModerationGate moderationGate;
	private final EngagementService engagementService;
	private final AudienceService audienceService;
	private final ProfileService profileService;
	private final UserRepository userRepository;
	private final ContentIndex contentIndex;
	// Watch history is content-type generic; it lives in `video` only because that
	// is where it was first needed. Shorts reuse it so "already seen" is one table.
	private final WatchHistoryService watchHistoryService;
	private final ApplicationEventPublisher events;

	public ShortResponse create(IdentityContext identity, CreateShortRequest request) {
		if (!storageService.exists(request.videoKey())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "MEDIA_NOT_FOUND",
					"No uploaded file matches that key — upload the clip first");
		}
		if (request.duration() > Short.MAX_DURATION_SECONDS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "SHORT_TOO_LONG",
					"Shorts are capped at " + Short.MAX_DURATION_SECONDS + " seconds — upload it as a video instead");
		}
		Short remixOf = resolveRemixTarget(request.remixOfId());
		ModerationVerdict verdict = moderationGate.check(request.caption());

		String caption = request.caption() == null ? "" : request.caption();
		Short clip = Short.builder()
				.author(Author.from(identity))
				.caption(caption)
				.videoKey(request.videoKey())
				.thumbnailKey(request.thumbnailKey())
				.duration(request.duration())
				.sizeBytes(request.sizeBytes())
				.hashtags(new ArrayList<>(TextParser.hashtags(caption)))
				.mentions(new ArrayList<>(TextParser.mentions(caption)))
				.keywords(new ArrayList<>(TextParser.keywords(caption)))
				.soundId(resolveSoundId(request, remixOf, identity))
				.soundName(resolveSoundName(request, remixOf, identity))
				.remixOfId(remixOf == null ? null : remixOf.getId())
				.visibility(resolveVisibility(identity, request.visibility()))
				.allowRemix(request.allowRemix() == null || request.allowRemix())
				.commentsEnabled(request.commentsEnabled() == null || request.commentsEnabled())
				.flagged(verdict.flagged())
				.moderationScore(verdict.score())
				.moderationReasons(new ArrayList<>(verdict.reasons()))
				.build();

		Short saved = shortRepository.save(clip);
		if (remixOf != null) {
			contentIndex.increment(ContentType.SHORT, remixOf.getId(), "remixCount", 1);
		}
		if (identity.mode() == IdentityMode.PUBLIC) {
			profileService.recordContentPublished(identity.userId());
		}
		publishSideEffects(identity, saved);
		return toResponse(identity, saved, null);
	}

	public ShortResponse update(IdentityContext identity, String shortId, UpdateShortRequest request) {
		Short clip = require(shortId);
		audienceService.requireOwner(identity, clip.getAuthor());

		if (request.caption() != null) {
			ModerationVerdict verdict = moderationGate.check(request.caption());
			clip.setCaption(request.caption());
			clip.setHashtags(new ArrayList<>(TextParser.hashtags(request.caption())));
			clip.setMentions(new ArrayList<>(TextParser.mentions(request.caption())));
			clip.setKeywords(new ArrayList<>(TextParser.keywords(request.caption())));
			clip.setFlagged(verdict.flagged());
			clip.setModerationScore(verdict.score());
			clip.setModerationReasons(new ArrayList<>(verdict.reasons()));
		}
		if (request.thumbnailKey() != null) {
			clip.setThumbnailKey(request.thumbnailKey());
		}
		if (request.visibility() != null) {
			clip.setVisibility(resolveVisibility(identity, request.visibility()));
		}
		if (request.allowRemix() != null) {
			clip.setAllowRemix(request.allowRemix());
		}
		if (request.commentsEnabled() != null) {
			clip.setCommentsEnabled(request.commentsEnabled());
		}
		return toResponse(identity, shortRepository.save(clip), null);
	}

	public void delete(IdentityContext identity, String shortId) {
		Short clip = require(shortId);
		audienceService.requireOwner(identity, clip.getAuthor());
		clip.setDeleted(true);
		shortRepository.save(clip);
		if (clip.getVideoKey() != null) {
			storageService.delete(clip.getVideoKey());
		}
		engagementService.purgeContent(ContentType.SHORT, shortId);
		if (clip.getAuthor() != null && clip.getAuthor().getMode() == IdentityMode.PUBLIC) {
			profileService.recordContentRemoved(identity.userId());
		}
	}

	public ShortResponse get(IdentityContext identity, String shortId) {
		Short clip = require(shortId);
		audienceService.requireCanView(identity, clip.getAuthor(), clip.getVisibility());
		return toResponse(identity, clip, null);
	}

	/**
	 * The vertical feed. Clips the viewer has already watched are filtered out
	 * server-side, so an infinite scroll never loops back on itself.
	 */
	public PageResponse<ShortResponse> feed(IdentityContext identity, Pageable pageable) {
		List<String> seen = watchHistoryService.seenContentIds(identity.userId(), ContentType.SHORT);
		Pageable ranked = withSort(pageable, Sort.by(Sort.Direction.DESC, "engagementScore", "createdAt"));
		Page<Short> page = shortRepository.findFeed(seen.isEmpty() ? List.of("") : seen, ranked);
		if (page.isEmpty() && !seen.isEmpty()) {
			// Everything has been seen — start the rotation over rather than show an empty feed.
			page = shortRepository.findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility.PUBLIC, pageable);
		}
		return toPage(identity, page);
	}

	public PageResponse<ShortResponse> trending(IdentityContext identity, Pageable pageable) {
		Instant since = Instant.now().minus(TRENDING_WINDOW_HOURS, ChronoUnit.HOURS);
		Pageable ranked = withSort(pageable, Sort.by(Sort.Direction.DESC, "engagementScore", "viewCount"));
		return toPage(identity, shortRepository.findTrending(since, ranked));
	}

	public PageResponse<ShortResponse> following(IdentityContext identity, Pageable pageable) {
		List<String> authors = audienceService.followingFeedAuthors(identity.userId()).stream()
				.map(UUID::toString)
				.toList();
		return toPage(identity, shortRepository
				.findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(authors, Visibility.PUBLIC,
						pageable));
	}

	public PageResponse<ShortResponse> byAuthor(IdentityContext identity, String actorId, Pageable pageable) {
		return toPage(identity,
				shortRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId, pageable));
	}

	public PageResponse<ShortResponse> byUsername(IdentityContext identity, String username, Pageable pageable) {
		UUID authorId = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username))
				.getId();
		return byAuthor(identity, authorId.toString(), pageable);
	}

	public PageResponse<ShortResponse> byHashtag(IdentityContext identity, String hashtag, Pageable pageable) {
		return toPage(identity, shortRepository.findByHashtagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				TextParser.normalizeTag(hashtag), Visibility.PUBLIC, pageable));
	}

	public PageResponse<ShortResponse> bySound(IdentityContext identity, String soundId, Pageable pageable) {
		return toPage(identity, shortRepository.findBySoundIdAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(soundId,
				Visibility.PUBLIC, pageable));
	}

	public PageResponse<ShortResponse> remixes(IdentityContext identity, String shortId, Pageable pageable) {
		return toPage(identity, shortRepository.findByRemixOfIdAndDeletedFalseOrderByCreatedAtDesc(shortId, pageable));
	}

	/**
	 * Records a view plus how much of the clip was actually watched. Completion is
	 * the ranking signal that matters for shorts, so it is captured here rather
	 * than inferred later.
	 */
	public void registerView(IdentityContext identity, String shortId, ShortViewRequest request) {
		Short clip = require(shortId);
		audienceService.requireCanView(identity, clip.getAuthor(), clip.getVisibility());

		contentIndex.increment(ContentType.SHORT, shortId, ContentIndex.VIEW_COUNT, 1);
		if (request != null && request.watchedSeconds() > 0) {
			contentIndex.increment(ContentType.SHORT, shortId, "watchTimeSeconds", request.watchedSeconds());
		}
		if (request != null && request.completed()) {
			contentIndex.increment(ContentType.SHORT, shortId, "completionCount", 1);
		}
		watchHistoryService.recordProgress(identity, ContentType.SHORT, shortId,
				new com.anvorax.video.dto.WatchProgressRequest(
						request == null ? clip.getDuration() : request.watchedSeconds(), clip.getDuration(), 0));
		rescore(shortId);

		if (clip.getAuthor() != null) {
			UUID ownerActorId = UUID.fromString(clip.getAuthor().getActorId());
			events.publishEvent(new DomainEvents.ContentViewed(ownerActorId, ContentType.SHORT, shortId,
					identity.actorId()));
			if (clip.getAuthor().getMode() == IdentityMode.PUBLIC) {
				profileService.recordViews(ownerActorId, 1);
			}
		}
	}

	public void registerShare(IdentityContext identity, String shortId) {
		require(shortId);
		contentIndex.increment(ContentType.SHORT, shortId, ContentIndex.SHARE_COUNT, 1);
		rescore(shortId);
	}

	public List<ShortResponse> byIds(IdentityContext identity, List<String> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		Map<String, Short> byId = shortRepository.findByIdInAndDeletedFalse(ids).stream()
				.collect(java.util.stream.Collectors.toMap(Short::getId, clip -> clip, (a, b) -> a));
		Map<String, ViewerState> states = identity == null
				? Map.of()
				: engagementService.viewerStates(identity.userId(), ContentType.SHORT, ids);
		return ids.stream().map(byId::get).filter(java.util.Objects::nonNull)
				.map(clip -> toResponse(identity, clip, states.get(clip.getId())))
				.toList();
	}

	public Short require(String shortId) {
		return shortRepository.findById(shortId)
				.filter(clip -> !clip.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Short", shortId));
	}

	/**
	 * Weighted engagement, read back from the freshly incremented document so the
	 * score reflects the atomic {@code $inc} rather than a stale in-memory copy.
	 *
	 * <p>Completion outweighs a like because finishing a clip is a costlier,
	 * harder-to-fake signal than tapping a heart.
	 */
	private void rescore(String shortId) {
		shortRepository.findById(shortId).ifPresent(clip -> {
			double views = Math.max(clip.getViewCount(), 1);
			double score = (clip.getCompletionCount() * 3.0
					+ clip.getLikeCount() * 2.0
					+ clip.getCommentCount() * 2.5
					+ clip.getShareCount() * 4.0
					+ clip.getBookmarkCount() * 3.0
					- clip.getDislikeCount() * 2.0) / Math.sqrt(views);
			// Age decay keeps yesterday's winner from permanently occupying the feed.
			long hours = Math.max(1, ChronoUnit.HOURS.between(clip.getCreatedAt(), Instant.now()));
			clip.setEngagementScore(score / Math.pow(1 + hours, 0.3));
			shortRepository.save(clip);
		});
	}

	private void publishSideEffects(IdentityContext identity, Short clip) {
		if (clip.getVisibility() == Visibility.PUBLIC || clip.getVisibility() == Visibility.FOLLOWERS) {
			events.publishEvent(new DomainEvents.ContentPublished(identity.actorId(), identity.displayHandle(),
					ContentType.SHORT, clip.getId(), TextParser.excerpt(clip.getCaption(), 80),
					identity.mode() == IdentityMode.ANONYMOUS));
		}
		if (!clip.getMentions().isEmpty()) {
			events.publishEvent(new DomainEvents.UsersMentioned(identity.actorId(), identity.displayHandle(),
					clip.getMentions(), ContentType.SHORT, clip.getId()));
		}
	}

	private Short resolveRemixTarget(String remixOfId) {
		if (remixOfId == null || remixOfId.isBlank()) {
			return null;
		}
		Short target = require(remixOfId);
		if (!target.isAllowRemix()) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "REMIX_DISABLED",
					"The creator has turned off remixes for this short");
		}
		return target;
	}

	/** A remix inherits its source's sound, which is what makes sound pages cohere. */
	private String resolveSoundId(CreateShortRequest request, Short remixOf, IdentityContext identity) {
		if (request.soundId() != null && !request.soundId().isBlank()) {
			return request.soundId();
		}
		if (remixOf != null && remixOf.getSoundId() != null) {
			return remixOf.getSoundId();
		}
		return "original:" + identity.actorId();
	}

	private String resolveSoundName(CreateShortRequest request, Short remixOf, IdentityContext identity) {
		if (request.soundName() != null && !request.soundName().isBlank()) {
			return request.soundName();
		}
		if (remixOf != null && remixOf.getSoundName() != null) {
			return remixOf.getSoundName();
		}
		return "Original sound - " + identity.displayHandle();
	}

	private Visibility resolveVisibility(IdentityContext identity, Visibility requested) {
		Visibility visibility = requested == null ? Visibility.PUBLIC : requested;
		if (visibility == Visibility.FOLLOWERS && identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY",
					"Anonymous shorts cannot be limited to followers");
		}
		return visibility;
	}

	private Pageable withSort(Pageable pageable, Sort sort) {
		return org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
	}

	private PageResponse<ShortResponse> toPage(IdentityContext identity, Page<Short> page) {
		Map<String, ViewerState> states = identity == null
				? Map.of()
				: engagementService.viewerStates(identity.userId(), ContentType.SHORT,
						page.getContent().stream().map(Short::getId).toList());
		return PageResponse.from(page.map(clip -> toResponse(identity, clip, states.get(clip.getId()))));
	}

	private ShortResponse toResponse(IdentityContext identity, Short clip, ViewerState state) {
		ViewerState resolved = state != null || identity == null
				? state
				: engagementService.viewerStates(identity.userId(), ContentType.SHORT, List.of(clip.getId()))
						.get(clip.getId());
		boolean liked = resolved != null && resolved.liked();
		return new ShortResponse(
				clip.getId(),
				AuthorView.from(clip.getAuthor()),
				clip.getCaption(),
				storageService.url(clip.getVideoKey()),
				clip.getThumbnailKey() == null ? null : storageService.url(clip.getThumbnailKey()),
				clip.getDuration(),
				clip.getHashtags(),
				clip.getMentions(),
				clip.getSoundId(),
				clip.getSoundName(),
				clip.getRemixOfId(),
				clip.getRemixCount(),
				clip.getVisibility(),
				clip.isAllowRemix(),
				clip.isCommentsEnabled(),
				clip.getViewCount(),
				clip.getLikeCount(),
				clip.getDislikeCount(),
				clip.getCommentCount(),
				clip.getBookmarkCount(),
				clip.getShareCount(),
				clip.isFlagged(),
				clip.getCreatedAt(),
				liked,
				resolved != null && resolved.reaction() != null && !liked,
				resolved != null && resolved.bookmarked(),
				identity != null && clip.getAuthor() != null
						&& identity.actorId().toString().equals(clip.getAuthor().getActorId()));
	}
}
