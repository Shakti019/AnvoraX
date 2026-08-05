package com.anvorax.post.service;

import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.content.MediaAssembler;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.ContentType;
import com.anvorax.common.model.Visibility;
import com.anvorax.common.util.TextParser;
import com.anvorax.engagement.service.EngagementService;
import com.anvorax.engagement.service.EngagementService.ViewerState;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.moderation.model.ModerationVerdict;
import com.anvorax.moderation.service.ModerationGate;
import com.anvorax.post.dto.CreatePostRequest;
import com.anvorax.post.dto.PostResponse;
import com.anvorax.post.dto.UpdatePostRequest;
import com.anvorax.post.entity.Post;
import com.anvorax.post.mapper.PostMapper;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.profile.service.ProfileService;
import com.anvorax.user.repository.UserRepository;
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
public class PostService {

	private final PostRepository postRepository;
	private final PostMapper postMapper;
	private final MediaAssembler mediaAssembler;
	private final ModerationGate moderationGate;
	private final EngagementService engagementService;
	private final AudienceService audienceService;
	private final ProfileService profileService;
	private final ContentIndex contentIndex;
	private final UserRepository userRepository;
	private final ApplicationEventPublisher events;

	public PostResponse create(IdentityContext identity, CreatePostRequest request) {
		boolean hasText = request.text() != null && !request.text().isBlank();
		boolean hasMedia = request.mediaKeys() != null && !request.mediaKeys().isEmpty();
		if (!hasText && !hasMedia && request.repostOfId() == null) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_POST",
					"A post needs text, media, or something to repost");
		}

		ModerationVerdict verdict = moderationGate.check(request.text());
		Visibility visibility = resolveVisibility(identity, request.visibility());

		Post parent = request.replyToId() == null ? null : requirePost(request.replyToId());
		Post reposted = request.repostOfId() == null ? null : requirePost(request.repostOfId());

		Post post = Post.builder()
				.author(Author.from(identity))
				.title(blankToNull(request.title()))
				.text(request.text())
				.media(new ArrayList<>(mediaAssembler.fromKeys(request.mediaKeys())))
				.hashtags(new ArrayList<>(TextParser.hashtags(request.text())))
				.mentions(new ArrayList<>(TextParser.mentions(request.text())))
				.keywords(new ArrayList<>(TextParser.keywords(request.text())))
				.visibility(visibility)
				.communityId(request.communityId())
				.channelId(request.channelId())
				.replyToId(parent == null ? null : parent.getId())
				.repostOfId(reposted == null ? null : reposted.getId())
				.flagged(verdict.flagged())
				.moderationScore(verdict.score())
				.moderationReasons(new ArrayList<>(verdict.reasons()))
				.build();

		Post saved = postRepository.save(post);
		// rootId can only be set once the document has an id of its own.
		saved.setRootId(parent == null ? saved.getId() : rootIdOf(parent));
		saved = postRepository.save(saved);

		if (parent != null) {
			contentIndex.increment(ContentType.POST, parent.getId(), "replyCount", 1);
		}
		if (reposted != null) {
			contentIndex.increment(ContentType.POST, reposted.getId(), "repostCount", 1);
		}
		if (identity.mode() == IdentityMode.PUBLIC) {
			profileService.recordContentPublished(identity.userId());
		}

		publishSideEffects(identity, saved, visibility);
		return toResponse(identity, saved);
	}

	public PostResponse update(IdentityContext identity, String postId, UpdatePostRequest request) {
		Post post = requirePost(postId);
		audienceService.requireOwner(identity, post.getAuthor());

		if (request.title() != null) {
			post.setTitle(blankToNull(request.title()));
			post.setEdited(true);
		}
		if (request.text() != null) {
			ModerationVerdict verdict = moderationGate.check(request.text());
			post.setText(request.text());
			post.setHashtags(new ArrayList<>(TextParser.hashtags(request.text())));
			post.setMentions(new ArrayList<>(TextParser.mentions(request.text())));
			post.setKeywords(new ArrayList<>(TextParser.keywords(request.text())));
			post.setFlagged(verdict.flagged());
			post.setModerationScore(verdict.score());
			post.setModerationReasons(new ArrayList<>(verdict.reasons()));
			post.setEdited(true);
		}
		if (request.visibility() != null) {
			post.setVisibility(resolveVisibility(identity, request.visibility()));
		}
		if (request.pinned() != null) {
			post.setPinned(request.pinned());
		}
		return toResponse(identity, postRepository.save(post));
	}

	/**
	 * Soft delete: the row stays so replies keep their parent and moderation
	 * keeps its evidence, but the text is dropped and the item leaves every feed.
	 */
	public void delete(IdentityContext identity, String postId) {
		Post post = requirePost(postId);
		audienceService.requireOwner(identity, post.getAuthor());
		post.setDeleted(true);
		post.setTitle(null);
		post.setText(null);
		post.setMedia(new ArrayList<>());
		postRepository.save(post);
		engagementService.purgeContent(ContentType.POST, postId);
		if (post.getAuthor() != null && post.getAuthor().getMode() == IdentityMode.PUBLIC) {
			profileService.recordContentRemoved(identity.userId());
		}
	}

	public PostResponse get(IdentityContext identity, String postId) {
		Post post = requirePost(postId);
		audienceService.requireCanView(identity, post.getAuthor(), post.getVisibility());
		contentIndex.increment(ContentType.POST, postId, ContentIndex.VIEW_COUNT, 1);
		if (post.getAuthor() != null) {
			events.publishEvent(new DomainEvents.ContentViewed(UUID.fromString(post.getAuthor().getActorId()),
					ContentType.POST, postId, identity == null ? null : identity.actorId()));
		}
		return toResponse(identity, post);
	}

	public PageResponse<PostResponse> byAuthor(IdentityContext identity, String actorId, Pageable pageable) {
		return toPage(identity,
				postRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId, pageable));
	}

	public PageResponse<PostResponse> byUsername(IdentityContext identity, String username, Pageable pageable) {
		UUID authorId = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username))
				.getId();
		return byAuthor(identity, authorId.toString(), pageable);
	}

	/** Posts from the accounts the caller follows, plus their own. */
	public PageResponse<PostResponse> followingFeed(IdentityContext identity, Pageable pageable) {
		List<String> authors = audienceService.followingFeedAuthors(identity.userId()).stream()
				.map(UUID::toString)
				.toList();
		return toPage(identity, postRepository
				.findByAuthorActorIdInAndDeletedFalseAndVisibilityInOrderByCreatedAtDesc(
						authors, List.of(Visibility.PUBLIC, Visibility.FOLLOWERS), pageable));
	}

	public PageResponse<PostResponse> explore(IdentityContext identity, Pageable pageable) {
		return toPage(identity,
				postRepository.findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility.PUBLIC, pageable));
	}

	public PageResponse<PostResponse> byHashtag(IdentityContext identity, String hashtag, Pageable pageable) {
		String normalized = hashtag.startsWith("#") ? hashtag.substring(1) : hashtag;
		return toPage(identity, postRepository
				.findByHashtagsContainingAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
						normalized.toLowerCase(Locale.ROOT), Visibility.PUBLIC, pageable));
	}

	public PageResponse<PostResponse> byCommunity(IdentityContext identity, String communityId, Pageable pageable) {
		return toPage(identity,
				postRepository.findByCommunityIdAndDeletedFalseOrderByCreatedAtDesc(communityId, pageable));
	}

	public PageResponse<PostResponse> byChannel(IdentityContext identity, String channelId, Pageable pageable) {
		return toPage(identity,
				postRepository.findByChannelIdAndDeletedFalseOrderByCreatedAtDesc(channelId, pageable));
	}

	/** The whole conversation a post belongs to, oldest first. */
	public List<PostResponse> thread(IdentityContext identity, String postId) {
		Post post = requirePost(postId);
		String rootId = rootIdOf(post);
		List<Post> posts = postRepository.findByRootIdAndDeletedFalseOrderByCreatedAtAsc(rootId);
		return posts.stream()
				.filter(p -> audienceService.canView(identity, p.getAuthor(), p.getVisibility()))
				.map(p -> toResponse(identity, p))
				.toList();
	}

	public PageResponse<PostResponse> mentioning(IdentityContext identity, String username, Pageable pageable) {
		return toPage(identity, postRepository.findByMentionsContainingAndDeletedFalseOrderByCreatedAtDesc(
				username.toLowerCase(Locale.ROOT), pageable));
	}

	public Post requirePost(String postId) {
		return postRepository.findById(postId)
				.orElseThrow(() -> ResourceNotFoundException.of("Post", postId));
	}

	PageResponse<PostResponse> toPage(IdentityContext identity, Page<Post> page) {
		Map<String, ViewerState> states = identity == null
				? Map.of()
				: engagementService.viewerStates(identity.userId(), ContentType.POST,
						page.getContent().stream().map(Post::getId).toList());
		UUID actorId = identity == null ? null : identity.actorId();
		return PageResponse.from(page.map(post ->
				postMapper.toResponse(post, states.get(post.getId()), embeddedRepost(identity, post), actorId)));
	}

	PostResponse toResponse(IdentityContext identity, Post post) {
		ViewerState state = identity == null
				? null
				: engagementService.viewerStates(identity.userId(), ContentType.POST, List.of(post.getId()))
						.get(post.getId());
		return postMapper.toResponse(post, state, embeddedRepost(identity, post),
				identity == null ? null : identity.actorId());
	}

	/** One level deep only — a repost of a repost renders the immediate parent. */
	private PostResponse embeddedRepost(IdentityContext identity, Post post) {
		if (post.getRepostOfId() == null) {
			return null;
		}
		return postRepository.findById(post.getRepostOfId())
				.filter(original -> audienceService.canView(identity, original.getAuthor(), original.getVisibility()))
				.map(original -> postMapper.toResponse(original, null, null, null))
				.orElse(null);
	}

	private void publishSideEffects(IdentityContext identity, Post post, Visibility visibility) {
		if (visibility == Visibility.PUBLIC || visibility == Visibility.FOLLOWERS) {
			events.publishEvent(new DomainEvents.ContentPublished(identity.actorId(), identity.displayHandle(),
					ContentType.POST, post.getId(), TextParser.excerpt(post.getText(), 80),
					identity.mode() == IdentityMode.ANONYMOUS));
		}
		if (!post.getMentions().isEmpty()) {
			events.publishEvent(new DomainEvents.UsersMentioned(identity.actorId(), identity.displayHandle(),
					post.getMentions(), ContentType.POST, post.getId()));
		}
		if (post.getReplyToId() != null) {
			contentIndex.ownerActorId(ContentType.POST, post.getReplyToId()).ifPresent(ownerActorId ->
					events.publishEvent(new DomainEvents.CommentCreated(identity.actorId(), identity.displayHandle(),
							ownerActorId, ContentType.POST, post.getReplyToId(), post.getId(),
							TextParser.excerpt(post.getText(), 120))));
		}
	}

	/**
	 * {@code FOLLOWERS} means "the people who follow this account", which has no
	 * meaning for a pseudonym that nobody can follow.
	 */
	private Visibility resolveVisibility(IdentityContext identity, Visibility requested) {
		Visibility visibility = requested == null ? Visibility.PUBLIC : requested;
		if (visibility == Visibility.FOLLOWERS && identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_VISIBILITY",
					"Anonymous posts cannot be limited to followers");
		}
		return visibility;
	}

	private String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private String rootIdOf(Post post) {
		return post.getRootId() != null ? post.getRootId() : post.getId();
	}
}
