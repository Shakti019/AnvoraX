package com.anvorax.profile.service;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.Visibility;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.service.ActorResolver;
import com.anvorax.profile.repository.FollowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Answers "is this viewer allowed to see this?" for every content module.
 *
 * <p>Lives in {@code profile} rather than {@code common} because the answer
 * depends on the follow graph, and {@code common} must not depend on a feature
 * module.
 */
@Service
@RequiredArgsConstructor
public class AudienceService {

	private final FollowRepository followRepository;
	private final ActorResolver actorResolver;

	@Transactional(readOnly = true)
	public boolean canView(IdentityContext viewer, Author author, Visibility visibility) {
		if (visibility == null || visibility == Visibility.PUBLIC || visibility == Visibility.UNLISTED) {
			return true;
		}
		if (viewer == null || author == null || author.getActorId() == null) {
			return false;
		}
		UUID authorActorId = UUID.fromString(author.getActorId());
		if (isOwn(viewer, authorActorId)) {
			return true;
		}
		if (visibility == Visibility.PRIVATE) {
			return false;
		}
		// FOLLOWERS: only public-mode authors can use it, so the actor id is a user id.
		return followRepository.existsByFollowerIdAndFollowingId(viewer.userId(), authorActorId);
	}

	public void requireCanView(IdentityContext viewer, Author author, Visibility visibility) {
		if (!canView(viewer, author, visibility)) {
			// 404 rather than 403 — confirming that hidden content exists is itself a leak.
			throw new BusinessException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "Content not found");
		}
	}

	/** True when the acting identity, in either mode, belongs to the same account as the actor id. */
	@Transactional(readOnly = true)
	public boolean isOwn(IdentityContext viewer, UUID actorId) {
		if (viewer == null || actorId == null) {
			return false;
		}
		if (viewer.actorId().equals(actorId)) {
			return true;
		}
		return actorResolver.isOwnedBy(actorId, viewer.userId());
	}

	public void requireOwner(IdentityContext viewer, Author author) {
		if (author == null || author.getActorId() == null
				|| !isOwn(viewer, UUID.fromString(author.getActorId()))) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "NOT_OWNER", "You can only modify your own content");
		}
	}

	/** The author ids whose content belongs in this viewer's following feed. */
	@Transactional(readOnly = true)
	public List<UUID> followingFeedAuthors(UUID viewerUserId) {
		List<UUID> authors = new ArrayList<>(followRepository.findFollowedUserIds(viewerUserId));
		authors.add(viewerUserId);
		return authors;
	}
}
