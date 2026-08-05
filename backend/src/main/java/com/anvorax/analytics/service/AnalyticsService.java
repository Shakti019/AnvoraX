package com.anvorax.analytics.service;

import com.anvorax.analytics.model.AnalyticsModels.Counter;
import com.anvorax.analytics.model.AnalyticsModels.CreatorAnalyticsResponse;
import com.anvorax.analytics.model.AnalyticsModels.PlatformAnalyticsResponse;
import com.anvorax.comment.repository.CommentRepository;
import com.anvorax.community.repository.CommunityChannelRepository;
import com.anvorax.community.repository.CommunityMembershipRepository;
import com.anvorax.community.repository.CommunityRepository;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.moderation.model.ModerationModels.ReportStatus;
import com.anvorax.moderation.repository.ContentReportRepository;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.profile.repository.FollowRepository;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.story.repository.StoryRepository;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final CommunityChannelRepository communityChannelRepository;
	private final CommunityMembershipRepository communityMembershipRepository;
	private final PostRepository postRepository;
	private final VideoRepository videoRepository;
	private final ShortRepository shortRepository;
	private final StoryRepository storyRepository;
	private final CommentRepository commentRepository;
	private final FollowRepository followRepository;
	private final ContentReportRepository reportRepository;

	public CreatorAnalyticsResponse creator(IdentityContext viewer) {
		String actorId = viewer.actorId().toString();
		return new CreatorAnalyticsResponse(
				viewer.displayHandle(),
				postRepository.countByAuthorActorIdAndDeletedFalse(actorId),
				videoRepository.countByAuthorActorIdAndDeletedFalse(actorId),
				shortRepository.countByAuthorActorIdAndDeletedFalse(actorId),
				storyRepository.countByAuthorActorIdAndDeletedFalse(actorId),
				commentRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId, org.springframework.data.domain.Pageable.unpaged()).getTotalElements(),
				followRepository.countByFollowingId(viewer.userId()),
				followRepository.countByFollowerId(viewer.userId()),
				communityMembershipRepository.findByMemberUserId(viewer.userId()).size(),
				List.of(new Counter("posts", postRepository.countByAuthorActorIdAndDeletedFalse(actorId)),
						new Counter("videos", videoRepository.countByAuthorActorIdAndDeletedFalse(actorId)),
						new Counter("shorts", shortRepository.countByAuthorActorIdAndDeletedFalse(actorId)),
						new Counter("stories", storyRepository.countByAuthorActorIdAndDeletedFalse(actorId)),
						new Counter("comments", commentRepository.findByAuthorActorIdAndDeletedFalseOrderByCreatedAtDesc(actorId, org.springframework.data.domain.Pageable.unpaged()).getTotalElements())));
	}

	public PlatformAnalyticsResponse platform() {
		return new PlatformAnalyticsResponse(
				userRepository.count(),
				communityRepository.count(),
				communityChannelRepository.count(),
				postRepository.count(),
				videoRepository.count(),
				shortRepository.count(),
				storyRepository.count(),
				commentRepository.count(),
				reportRepository.countByStatus(ReportStatus.OPEN) + reportRepository.countByStatus(ReportStatus.REVIEWING),
				Instant.now());
	}
}