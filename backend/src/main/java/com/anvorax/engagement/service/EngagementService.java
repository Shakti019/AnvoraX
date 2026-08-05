package com.anvorax.engagement.service;

import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.model.ContentType;
import com.anvorax.engagement.dto.BookmarkResponse;
import com.anvorax.engagement.dto.EngagementStateResponse;
import com.anvorax.engagement.entity.Bookmark;
import com.anvorax.engagement.entity.Reaction;
import com.anvorax.engagement.entity.ReactionType;
import com.anvorax.engagement.repository.BookmarkRepository;
import com.anvorax.engagement.repository.ReactionRepository;
import com.anvorax.identity.model.IdentityContext;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EngagementService {

	private final ReactionRepository reactionRepository;
	private final BookmarkRepository bookmarkRepository;
	private final ContentIndex contentIndex;
	private final ApplicationEventPublisher events;

	/**
	 * Sets, flips or clears a reaction in one call.
	 *
	 * <p>Pressing like twice removes the like; pressing dislike on a liked item
	 * moves the vote and adjusts both counters. Doing this in one method keeps
	 * the counter arithmetic in a single place where it can be seen to balance.
	 */
	@Transactional
	public EngagementStateResponse react(IdentityContext identity, ContentType type, String contentId,
			ReactionType requested) {
		contentIndex.requireExists(type, contentId);
		UUID actorId = identity.actorId();

		Optional<Reaction> existing = reactionRepository
				.findByActorIdAndContentTypeAndContentId(actorId, type, contentId);

		if (existing.isPresent()) {
			Reaction reaction = existing.get();
			if (reaction.getType() == requested) {
				reactionRepository.delete(reaction);
				contentIndex.increment(type, contentId, counterFor(requested), -1);
				return state(identity, type, contentId);
			}
			contentIndex.increment(type, contentId, counterFor(reaction.getType()), -1);
			reaction.setType(requested);
			reactionRepository.save(reaction);
		} else {
			reactionRepository.save(Reaction.builder()
					.actorId(actorId)
					.ownerUserId(identity.userId())
					.contentType(type)
					.contentId(contentId)
					.type(requested)
					.build());
		}
		contentIndex.increment(type, contentId, counterFor(requested), 1);

		if (requested == ReactionType.LIKE) {
			contentIndex.ownerActorId(type, contentId).ifPresent(ownerActorId ->
					events.publishEvent(new DomainEvents.ContentReacted(actorId, identity.displayHandle(),
							ownerActorId, type, contentId, ReactionType.LIKE.name())));
		}
		return state(identity, type, contentId);
	}

	@Transactional
	public EngagementStateResponse clearReaction(IdentityContext identity, ContentType type, String contentId) {
		reactionRepository.findByActorIdAndContentTypeAndContentId(identity.actorId(), type, contentId)
				.ifPresent(reaction -> {
					reactionRepository.delete(reaction);
					contentIndex.increment(type, contentId, counterFor(reaction.getType()), -1);
				});
		return state(identity, type, contentId);
	}

	@Transactional
	public EngagementStateResponse bookmark(IdentityContext identity, ContentType type, String contentId,
			String collectionName) {
		contentIndex.requireExists(type, contentId);
		UUID userId = identity.userId();
		if (bookmarkRepository.findByUserIdAndContentTypeAndContentId(userId, type, contentId).isEmpty()) {
			bookmarkRepository.save(Bookmark.builder()
					.userId(userId)
					.contentType(type)
					.contentId(contentId)
					.collectionName(collectionName == null || collectionName.isBlank() ? "Saved" : collectionName)
					.build());
			contentIndex.increment(type, contentId, ContentIndex.BOOKMARK_COUNT, 1);
		}
		return state(identity, type, contentId);
	}

	@Transactional
	public EngagementStateResponse removeBookmark(IdentityContext identity, ContentType type, String contentId) {
		bookmarkRepository.findByUserIdAndContentTypeAndContentId(identity.userId(), type, contentId)
				.ifPresent(bookmark -> {
					bookmarkRepository.delete(bookmark);
					contentIndex.increment(type, contentId, ContentIndex.BOOKMARK_COUNT, -1);
				});
		return state(identity, type, contentId);
	}

	@Transactional(readOnly = true)
	public PageResponse<BookmarkResponse> bookmarks(UUID userId, ContentType type, Pageable pageable) {
		Page<Bookmark> page = type == null
				? bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
				: bookmarkRepository.findByUserIdAndContentTypeOrderByCreatedAtDesc(userId, type, pageable);
		return PageResponse.from(page.map(bookmark -> new BookmarkResponse(bookmark.getId(),
				bookmark.getContentType(), bookmark.getContentId(), bookmark.getCollectionName(),
				bookmark.getCreatedAt())));
	}

	@Transactional(readOnly = true)
	public List<String> collections(UUID userId) {
		return bookmarkRepository.findCollections(userId);
	}

	@Transactional(readOnly = true)
	public EngagementStateResponse state(IdentityContext identity, ContentType type, String contentId) {
		ReactionType mine = reactionRepository
				.findByActorIdAndContentTypeAndContentId(identity.actorId(), type, contentId)
				.map(Reaction::getType)
				.orElse(null);
		boolean bookmarked = bookmarkRepository
				.findByUserIdAndContentTypeAndContentId(identity.userId(), type, contentId)
				.isPresent();
		return new EngagementStateResponse(type, contentId, mine, bookmarked,
				reactionRepository.countByContentTypeAndContentIdAndType(type, contentId, ReactionType.LIKE),
				reactionRepository.countByContentTypeAndContentIdAndType(type, contentId, ReactionType.DISLIKE));
	}

	/**
	 * Viewer state for a whole feed page in two queries. Feeds call this instead
	 * of {@link #state} per item.
	 */
	@Transactional(readOnly = true)
	public Map<String, ViewerState> viewerStates(UUID userId, ContentType type, Collection<String> contentIds) {
		if (contentIds == null || contentIds.isEmpty()) {
			return Map.of();
		}
		Map<String, ReactionType> reactions = reactionRepository.findOwnReactions(userId, type, contentIds).stream()
				.collect(Collectors.toMap(Reaction::getContentId, Reaction::getType, (a, b) -> a));
		Set<String> bookmarked = new HashSet<>(bookmarkRepository.findBookmarkedIds(userId, type, contentIds));
		return contentIds.stream().distinct().collect(Collectors.toMap(Function.identity(),
				id -> new ViewerState(reactions.get(id), bookmarked.contains(id))));
	}

	/** Removes all engagement rows for content that no longer exists. */
	@Transactional
	public void purgeContent(ContentType type, String contentId) {
		reactionRepository.deleteByContentTypeAndContentId(type, contentId);
	}

	public record ViewerState(ReactionType reaction, boolean bookmarked) {

		public boolean liked() {
			return reaction == ReactionType.LIKE;
		}
	}

	private String counterFor(ReactionType type) {
		return type == ReactionType.LIKE ? ContentIndex.LIKE_COUNT : ContentIndex.DISLIKE_COUNT;
	}
}
