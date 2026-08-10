package com.anvorax.search.service;

import com.anvorax.comment.entity.Comment;
import com.anvorax.common.util.TextParser;
import com.anvorax.community.repository.CommunityChannelRepository;
import com.anvorax.community.repository.CommunityRepository;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.Visibility;
import com.anvorax.comment.repository.CommentRepository;
import com.anvorax.post.entity.Post;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.search.model.SearchModels.SearchHit;
import com.anvorax.search.model.SearchModels.SearchResponse;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.story.entity.Story;
import com.anvorax.story.repository.StoryRepository;
import com.anvorax.video.entity.Video;
import com.anvorax.video.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class SearchService {

	/** How much of a hit's text the result list previews. */
	private static final int SNIPPET_LENGTH = 140;

	private final PostRepository postRepository;
	private final VideoRepository videoRepository;
	private final ShortRepository shortRepository;
	private final StoryRepository storyRepository;
	private final CommentRepository commentRepository;
	private final CommunityRepository communityRepository;
	private final CommunityChannelRepository communityChannelRepository;
	private final MongoTemplate mongoTemplate;

	public SearchResponse search(String query, Pageable pageable) {
		String trimmed = query == null ? "" : query.trim();
		List<SearchHit> hits = new ArrayList<>();
		if (!trimmed.isBlank()) {
			hits.addAll(fromPosts(postRepository.search(trimmed, PageRequest.of(0, pageable.getPageSize())).getContent()));
			hits.addAll(fromVideos(videoRepository.search(trimmed, PageRequest.of(0, pageable.getPageSize())).getContent()));
			hits.addAll(fromShorts(shortRepository.findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(Visibility.PUBLIC,
					PageRequest.of(0, pageable.getPageSize())).getContent().stream()
					.filter(item -> matches(item.getCaption(), trimmed) || matches(join(item.getHashtags()), trimmed))
					.toList()));
			hits.addAll(fromStories(findStories(trimmed, pageable.getPageSize())));
			hits.addAll(fromComments(findComments(trimmed, pageable.getPageSize())));
			hits.addAll(fromCommunities(query, pageable.getPageSize()));
			hits.addAll(fromChannels(query, pageable.getPageSize()));
		}
		hits.sort(Comparator.comparingDouble(SearchHit::score).reversed().thenComparing(SearchHit::createdAt,
				Comparator.nullsLast(Comparator.reverseOrder())));
		List<SearchHit> trending = trending(PageRequest.of(0, pageable.getPageSize())).trending();
		int end = Math.min(pageable.getPageSize(), hits.size());
		return new SearchResponse(trimmed, hits.subList(0, end), trending);
	}

	public SearchResponse trending(Pageable pageable) {
		Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
		List<SearchHit> hits = new ArrayList<>();
		hits.addAll(trendingPosts(postRepository.findRecentPublic(since, PageRequest.of(0, pageable.getPageSize()))));
		hits.addAll(trendingVideos(videoRepository.findRecentPublic(since, PageRequest.of(0, pageable.getPageSize()))));
		hits.addAll(trendingShorts(shortRepository.findTrending(since, PageRequest.of(0, pageable.getPageSize())).getContent()));
		hits.addAll(trendingStories(findRecentStories(since, pageable.getPageSize())));
		hits.sort(Comparator.comparingDouble(SearchHit::score).reversed().thenComparing(SearchHit::createdAt,
				Comparator.nullsLast(Comparator.reverseOrder())));
		int end = Math.min(pageable.getPageSize(), hits.size());
		return new SearchResponse("trending", List.of(), hits.stream().limit(end).toList());
	}

	private List<SearchHit> fromPosts(List<Post> posts) {
		return posts.stream().map(post -> new SearchHit("POST", post.getId(), post.getText(), snippet(post.getText()),
				post.getAuthor() == null ? null : post.getAuthor().getHandle(), post.getCreatedAt(), score(post.getLikeCount(), post.getCommentCount(), post.getViewCount(), post.getCreatedAt()))).toList();
	}

	private List<SearchHit> fromVideos(List<Video> videos) {
		return videos.stream().map(video -> new SearchHit("VIDEO", video.getId(), video.getTitle(), snippet(video.getDescription()),
				video.getAuthor() == null ? null : video.getAuthor().getHandle(), video.getCreatedAt(), score(video.getLikeCount(), video.getCommentCount(), video.getViewCount(), video.getCreatedAt()))).toList();
	}

	private List<SearchHit> fromShorts(List<Short> shorts) {
		return shorts.stream().map(shortItem -> new SearchHit("SHORT", shortItem.getId(), shortItem.getCaption(), snippet(shortItem.getCaption()),
				shortItem.getAuthor() == null ? null : shortItem.getAuthor().getHandle(), shortItem.getCreatedAt(), score(shortItem.getLikeCount(), shortItem.getCommentCount(), shortItem.getViewCount(), shortItem.getCreatedAt()))).toList();
	}

	private List<SearchHit> fromStories(List<Story> stories) {
		return stories.stream().map(story -> new SearchHit("STORY", story.getId(), story.getCaption(), snippet(story.getCaption()),
				story.getAuthor() == null ? null : story.getAuthor().getHandle(), story.getCreatedAt(), score(story.getLikeCount(), story.getCommentCount(), story.getViewCount(), story.getCreatedAt()))).toList();
	}

	private List<SearchHit> fromComments(List<Comment> comments) {
		return comments.stream().map(comment -> new SearchHit("COMMENT", comment.getId(), comment.getText(), snippet(comment.getText()),
				comment.getAuthor() == null ? null : comment.getAuthor().getHandle(), comment.getCreatedAt(), score(comment.getLikeCount(), comment.getReplyCount(), 0, comment.getCreatedAt()))).toList();
	}

	private List<SearchHit> fromCommunities(String query, int size) {
		return communityRepository.findByNameContainingIgnoreCaseAndDeletedFalseOrderByCreatedAtDesc(query, PageRequest.of(0, size))
				.getContent().stream().map(community -> new SearchHit("COMMUNITY", community.getId().toString(), community.getName(), snippet(community.getDescription()), null, community.getCreatedAt(), community.getCreatedAt() == null ? 0 : community.getCreatedAt().toEpochMilli())).toList();
	}

	private List<SearchHit> fromChannels(String query, int size) {
		Query mongoQuery = Query.query(Criteria.where("deleted").is(false).orOperator(Criteria.where("name").regex(query, "i"), Criteria.where("description").regex(query, "i")));
		return mongoTemplate.find(mongoQuery.with(PageRequest.of(0, size)), com.anvorax.community.entity.CommunityChannel.class)
				.stream().map(channel -> new SearchHit("CHANNEL", channel.getId().toString(), channel.getName(), snippet(channel.getDescription()), null, channel.getCreatedAt(), channel.getCreatedAt() == null ? 0 : channel.getCreatedAt().toEpochMilli())).toList();
	}

	private List<Story> findStories(String query, int size) {
		Query mongoQuery = Query.query(Criteria.where("deleted").is(false).and("caption").regex(query, "i"));
		return mongoTemplate.find(mongoQuery.with(PageRequest.of(0, size)), Story.class);
	}

	private List<Comment> findComments(String query, int size) {
		Query mongoQuery = Query.query(Criteria.where("deleted").is(false).and("text").regex(query, "i"));
		return mongoTemplate.find(mongoQuery.with(PageRequest.of(0, size)), Comment.class);
	}

	private List<Story> findRecentStories(Instant since, int size) {
		Query mongoQuery = Query.query(Criteria.where("deleted").is(false).and("visibility").is(Visibility.PUBLIC).and("createdAt").gte(since));
		return mongoTemplate.find(mongoQuery.with(PageRequest.of(0, size)), Story.class);
	}

	private List<SearchHit> trendingPosts(List<Post> posts) {
		return posts.stream().map(post -> new SearchHit("POST", post.getId(), post.getText(), snippet(post.getText()), post.getAuthor() == null ? null : post.getAuthor().getHandle(), post.getCreatedAt(), score(post.getLikeCount(), post.getCommentCount(), post.getViewCount(), post.getCreatedAt()))).toList();
	}

	private List<SearchHit> trendingVideos(List<Video> videos) {
		return videos.stream().map(video -> new SearchHit("VIDEO", video.getId(), video.getTitle(), snippet(video.getDescription()), video.getAuthor() == null ? null : video.getAuthor().getHandle(), video.getCreatedAt(), score(video.getLikeCount(), video.getCommentCount(), video.getViewCount(), video.getCreatedAt()))).toList();
	}

	private List<SearchHit> trendingShorts(List<Short> shorts) {
		return shorts.stream().map(shortItem -> new SearchHit("SHORT", shortItem.getId(), shortItem.getCaption(), snippet(shortItem.getCaption()), shortItem.getAuthor() == null ? null : shortItem.getAuthor().getHandle(), shortItem.getCreatedAt(), shortItem.getEngagementScore())).toList();
	}

	private List<SearchHit> trendingStories(List<Story> stories) {
		return stories.stream().map(story -> new SearchHit("STORY", story.getId(), story.getCaption(), snippet(story.getCaption()), story.getAuthor() == null ? null : story.getAuthor().getHandle(), story.getCreatedAt(), score(story.getLikeCount(), story.getCommentCount(), story.getViewCount(), story.getCreatedAt()))).toList();
	}

	private boolean matches(String value, String query) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
	}

	private String join(List<String> values) {
		return values == null ? "" : String.join(" ", values);
	}

	private String snippet(String text) {
		return TextParser.truncate(text, SNIPPET_LENGTH);
	}

	private double score(long likes, long comments, long views, Instant createdAt) {
		double ageHours = createdAt == null ? 0 : Math.max(1, ChronoUnit.HOURS.between(createdAt, Instant.now()));
		return likes * 2.0 + comments * 3.0 + views * 0.1 + (100.0 / ageHours);
	}
}