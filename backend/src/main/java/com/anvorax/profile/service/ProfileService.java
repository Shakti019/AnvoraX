package com.anvorax.profile.service;

import com.anvorax.celebrity.service.CelebrityService;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.profile.dto.CreatorProfileResponse;
import com.anvorax.profile.dto.UpdateCreatorProfileRequest;
import com.anvorax.profile.entity.CreatorProfile;
import com.anvorax.profile.repository.CreatorProfileRepository;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.user.entity.User;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileService {

	private final CreatorProfileRepository creatorProfileRepository;
	private final FollowRepository followRepository;
	private final UserRepository userRepository;
	private final CelebrityService celebrityService;

	/** Profiles are created on demand so registration stays a single insert. */
	@Transactional
	public CreatorProfile getOrCreate(User user) {
		return creatorProfileRepository.findByUserId(user.getId())
				.orElseGet(() -> creatorProfileRepository.save(
						CreatorProfile.builder().user(user).build()));
	}

	@Transactional
	public CreatorProfileResponse getByUsername(String username, UUID viewerId) {
		User owner = userRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username));
		return toResponse(getOrCreate(owner), owner, viewerId);
	}

	@Transactional
	public CreatorProfileResponse updateOwn(User user, UpdateCreatorProfileRequest request) {
		CreatorProfile profile = getOrCreate(user);
		if (request.bannerUrl() != null) {
			profile.setBannerUrl(request.bannerUrl());
		}
		if (request.location() != null) {
			profile.setLocation(request.location());
		}
		if (request.websiteUrl() != null) {
			profile.setWebsiteUrl(request.websiteUrl());
		}
		if (request.tagline() != null) {
			profile.setTagline(request.tagline());
		}
		return toResponse(creatorProfileRepository.save(profile), user, user.getId());
	}

	@Transactional
	public void recordContentPublished(UUID userId) {
		creatorProfileRepository.addContent(userId, 1);
	}

	@Transactional
	public void recordContentRemoved(UUID userId) {
		creatorProfileRepository.addContent(userId, -1);
	}

	@Transactional
	public void recordViews(UUID userId, long delta) {
		creatorProfileRepository.addViews(userId, delta);
	}

	CreatorProfileResponse toResponse(CreatorProfile profile, User owner, UUID viewerId) {
		boolean following = false;
		boolean subscribed = false;
		if (viewerId != null && !viewerId.equals(owner.getId())) {
			var edge = followRepository.findByFollowerIdAndFollowingId(viewerId, owner.getId());
			following = edge.isPresent();
			subscribed = edge.map(f -> f.isSubscribed()).orElse(false);
		}
		return new CreatorProfileResponse(
				owner.getId(), owner.getUsername(), owner.getDisplayName(), owner.getAvatarUrl(), owner.getBio(),
				profile.getBannerUrl(), profile.getLocation(), profile.getWebsiteUrl(), profile.getTagline(),
				profile.getFollowerCount(), profile.getFollowingCount(), profile.getSubscriberCount(),
				profile.getContentCount(), profile.getTotalViews(), following, subscribed,
				// A public user's actor id is their user id, which is what the board is
				// keyed by; anonymous identities are never crowned, so nothing else maps.
				celebrityService.badgeFor(owner.getId()));
	}
}
