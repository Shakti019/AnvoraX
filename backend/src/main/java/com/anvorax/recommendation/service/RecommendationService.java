package com.anvorax.recommendation.service;

import com.anvorax.common.model.Visibility;
import com.anvorax.common.util.TextParser;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.post.entity.Post;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.recommendation.model.RecommendationModels.FeedItem;
import com.anvorax.recommendation.model.RecommendationModels.FeedResponse;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.story.entity.Story;
import com.anvorax.story.repository.StoryRepository;
import com.anvorax.video.entity.Video;
import com.anvorax.video.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecommendationService {

	/** How much of an item's text the feed card previews. */
	private static final int SNIPPET_LENGTH = 140;

	private final AudienceService audienceService;
	private final PostRepository postRepository;
	private final VideoRepository videoRepository;
	private final ShortRepository shortRepository;
	private final StoryRepository storyRepository;

	public FeedResponse feed(IdentityContext viewer, Pageable pageable) {
		List<String> followFeedAuthors = audienceService.followingFeedAuthors(viewer.userId()).stream().map(Object::toString).toList();
		List<FeedItem> items = new ArrayList<>();
		items.addAll(fromPosts(postRepository.findByAuthorActorIdInAndDeletedFalseAndVisibilityInOrderByCreatedAtDesc(
				followFeedAuthors, List.of(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.UNLISTED), PageRequest.of(0, pageable.getPageSize())).getContent(), "FOLLOWING"));
		items.addAll(fromVideos(videoRepository.findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				followFeedAuthors, Visibility.PUBLIC, PageRequest.of(0, pageable.getPageSize())).getContent(), "FOLLOWING"));
		items.addAll(fromShorts(shortRepository.findByAuthorActorIdInAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
				followFeedAuthors, Visibility.PUBLIC, PageRequest.of(0, pageable.getPageSize())).getContent(), "FOLLOWING"));
		items.addAll(fromStories(storyRepository.findActiveByAuthors(followFeedAuthors, Instant.now()), "FOLLOWING"));
		items.sort(Comparator.comparingDouble(FeedItem::score).reversed().thenComparing(FeedItem::createdAt, Comparator.nullsLast(Comparator.reverseOrder())));
		int end = Math.min(pageable.getPageSize(), items.size());
		return new FeedResponse("for-you", items.subList(0, end));
	}

	public FeedResponse explore(Pageable pageable) {
		List<FeedItem> items = new ArrayList<>();
		items.addAll(fromPosts(postRepository.findRecentPublic(Instant.now().minus(10, ChronoUnit.DAYS), PageRequest.of(0, pageable.getPageSize())), "TRENDING"));
		items.addAll(fromVideos(videoRepository.findRecentPublic(Instant.now().minus(10, ChronoUnit.DAYS), PageRequest.of(0, pageable.getPageSize())), "TRENDING"));
		items.addAll(fromShorts(shortRepository.findTrending(Instant.now().minus(10, ChronoUnit.DAYS), PageRequest.of(0, pageable.getPageSize())).getContent(), "TRENDING"));
		items.addAll(fromStories(storyRepository.findActiveByAuthors(List.of(), Instant.now()), "TRENDING"));
		items.sort(Comparator.comparingDouble(FeedItem::score).reversed());
		int end = Math.min(pageable.getPageSize(), items.size());
		return new FeedResponse("explore", items.subList(0, end));
	}

	private List<FeedItem> fromPosts(List<Post> posts, String reason) {
		return posts.stream().map(post -> new FeedItem("POST", post.getId(), post.getText(), snippet(post.getText()), post.getAuthor() == null ? null : post.getAuthor().getHandle(), post.getCreatedAt(), score(post.getLikeCount(), post.getCommentCount(), post.getViewCount(), post.getCreatedAt()), reason)).toList();
	}

	private List<FeedItem> fromVideos(List<Video> videos, String reason) {
		return videos.stream().map(video -> new FeedItem("VIDEO", video.getId(), video.getTitle(), snippet(video.getDescription()), video.getAuthor() == null ? null : video.getAuthor().getHandle(), video.getCreatedAt(), score(video.getLikeCount(), video.getCommentCount(), video.getViewCount(), video.getCreatedAt()), reason)).toList();
	}

	private List<FeedItem> fromShorts(List<Short> shorts, String reason) {
		return shorts.stream().map(shortItem -> new FeedItem("SHORT", shortItem.getId(), shortItem.getCaption(), snippet(shortItem.getCaption()), shortItem.getAuthor() == null ? null : shortItem.getAuthor().getHandle(), shortItem.getCreatedAt(), shortItem.getEngagementScore(), reason)).toList();
	}

	private List<FeedItem> fromStories(List<Story> stories, String reason) {
		return stories.stream().map(story -> new FeedItem("STORY", story.getId(), story.getCaption(), snippet(story.getCaption()), story.getAuthor() == null ? null : story.getAuthor().getHandle(), story.getCreatedAt(), score(story.getLikeCount(), story.getCommentCount(), story.getViewCount(), story.getCreatedAt()), reason)).toList();
	}

	private String snippet(String text) {
		return TextParser.truncate(text, SNIPPET_LENGTH);
	}

	private double score(long likes, long comments, long views, Instant createdAt) {
		double ageHours = createdAt == null ? 1 : Math.max(1, ChronoUnit.HOURS.between(createdAt, Instant.now()));
		return likes * 2.0 + comments * 3.0 + views * 0.05 + (100.0 / ageHours);
	}
}