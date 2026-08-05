package com.anvorax.profile.service;

import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.event.DomainEvents;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.profile.dto.FollowStateResponse;
import com.anvorax.profile.dto.FollowUserResponse;
import com.anvorax.profile.entity.Follow;
import com.anvorax.profile.repository.CreatorProfileRepository;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.user.entity.User;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FollowService {

	private final FollowRepository followRepository;
	private final CreatorProfileRepository creatorProfileRepository;
	private final UserRepository userRepository;
	private final ProfileService profileService;
	private final ApplicationEventPublisher events;

	@Transactional
	public FollowStateResponse follow(IdentityContext identity, String targetUsername, boolean subscribe) {
		User follower = requireRealAccount(identity, "follow");
		User target = requireUser(targetUsername);
		if (follower.getId().equals(target.getId())) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "SELF_FOLLOW", "You cannot follow yourself");
		}

		profileService.getOrCreate(follower);
		profileService.getOrCreate(target);

		Follow existing = followRepository.findByFollowerIdAndFollowingId(follower.getId(), target.getId())
				.orElse(null);
		if (existing == null) {
			followRepository.save(Follow.builder()
					.follower(follower)
					.following(target)
					.subscribed(subscribe)
					.build());
			creatorProfileRepository.addFollowers(target.getId(), 1);
			creatorProfileRepository.addFollowing(follower.getId(), 1);
			if (subscribe) {
				creatorProfileRepository.addSubscribers(target.getId(), 1);
			}
			events.publishEvent(new DomainEvents.FollowCreated(
					follower.getId(), follower.getUsername(), target.getId(), subscribe));
		} else if (subscribe && !existing.isSubscribed()) {
			existing.setSubscribed(true);
			creatorProfileRepository.addSubscribers(target.getId(), 1);
		}
		return state(follower.getId(), target.getId());
	}

	@Transactional
	public FollowStateResponse unfollow(IdentityContext identity, String targetUsername) {
		User follower = requireRealAccount(identity, "unfollow");
		User target = requireUser(targetUsername);
		followRepository.findByFollowerIdAndFollowingId(follower.getId(), target.getId()).ifPresent(follow -> {
			followRepository.delete(follow);
			creatorProfileRepository.addFollowers(target.getId(), -1);
			creatorProfileRepository.addFollowing(follower.getId(), -1);
			if (follow.isSubscribed()) {
				creatorProfileRepository.addSubscribers(target.getId(), -1);
			}
		});
		return state(follower.getId(), target.getId());
	}

	/** Toggles upload notifications on an existing follow. */
	@Transactional
	public FollowStateResponse setSubscribed(IdentityContext identity, String targetUsername, boolean subscribed) {
		User follower = requireRealAccount(identity, "subscribe");
		User target = requireUser(targetUsername);
		Follow follow = followRepository.findByFollowerIdAndFollowingId(follower.getId(), target.getId())
				.orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "NOT_FOLLOWING",
						"Follow the creator before changing your subscription"));
		if (follow.isSubscribed() != subscribed) {
			follow.setSubscribed(subscribed);
			creatorProfileRepository.addSubscribers(target.getId(), subscribed ? 1 : -1);
		}
		return state(follower.getId(), target.getId());
	}

	/**
	 * Marks one of <em>your</em> followers as a close friend. The direction matters:
	 * the account being followed owns the list, which is what makes close-friends
	 * stories work.
	 */
	@Transactional
	public FollowStateResponse setCloseFriend(IdentityContext identity, String followerUsername, boolean closeFriend) {
		User owner = requireRealAccount(identity, "manage close friends");
		User follower = requireUser(followerUsername);
		Follow follow = followRepository.findByFollowerIdAndFollowingId(follower.getId(), owner.getId())
				.orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "NOT_A_FOLLOWER",
						"Only your followers can be added to close friends"));
		follow.setCloseFriend(closeFriend);
		followRepository.save(follow);
		return state(follower.getId(), owner.getId());
	}

	@Transactional(readOnly = true)
	public List<FollowUserResponse> closeFriends(IdentityContext identity) {
		User owner = requireRealAccount(identity, "manage close friends");
		return followRepository.findByFollowingIdOrderByCreatedAtDesc(owner.getId(),
						org.springframework.data.domain.Pageable.unpaged()).stream()
				.filter(Follow::isCloseFriend)
				.map(follow -> toResponse(follow.getFollower(), follow))
				.toList();
	}

	@Transactional(readOnly = true)
	public PageResponse<FollowUserResponse> followers(String username, Pageable pageable) {
		User target = requireUser(username);
		Page<Follow> page = followRepository.findByFollowingIdOrderByCreatedAtDesc(target.getId(), pageable);
		return PageResponse.from(page.map(follow -> toResponse(follow.getFollower(), follow)));
	}

	@Transactional(readOnly = true)
	public PageResponse<FollowUserResponse> following(String username, Pageable pageable) {
		User source = requireUser(username);
		Page<Follow> page = followRepository.findByFollowerIdOrderByCreatedAtDesc(source.getId(), pageable);
		return PageResponse.from(page.map(follow -> toResponse(follow.getFollowing(), follow)));
	}

	@Transactional(readOnly = true)
	public List<UUID> followedUserIds(UUID followerId) {
		return followRepository.findFollowedUserIds(followerId);
	}

	@Transactional(readOnly = true)
	public List<UUID> subscriberIds(UUID creatorId) {
		return followRepository.findSubscriberIds(creatorId);
	}

	private FollowStateResponse state(UUID followerId, UUID targetId) {
		var edge = followRepository.findByFollowerIdAndFollowingId(followerId, targetId);
		return new FollowStateResponse(edge.isPresent(), edge.map(Follow::isSubscribed).orElse(false),
				edge.map(Follow::isCloseFriend).orElse(false), followRepository.countByFollowingId(targetId));
	}

	private FollowUserResponse toResponse(User user, Follow follow) {
		return new FollowUserResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getAvatarUrl(),
				follow.isSubscribed(), follow.isCloseFriend(), follow.getCreatedAt());
	}

	/**
	 * The social graph is a public-mode-only feature: a follow list attached to a
	 * pseudonym is one of the easiest ways to correlate it back to its owner.
	 */
	private User requireRealAccount(IdentityContext identity, String action) {
		if (identity.mode() == IdentityMode.ANONYMOUS) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "ANONYMOUS_NOT_ALLOWED",
					"Switch to your public identity to " + action);
		}
		return userRepository.findById(identity.userId())
				.orElseThrow(() -> ResourceNotFoundException.of("User", identity.userId()));
	}

	private User requireUser(String username) {
		return userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username));
	}
}
