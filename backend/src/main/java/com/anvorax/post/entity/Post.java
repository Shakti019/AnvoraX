package com.anvorax.post.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.model.Visibility;
import com.anvorax.moderation.model.Moderated;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * A text-first post: the microblog surface of AnvoraX.
 *
 * <p>Threads are modelled with {@code replyToId} (immediate parent) plus
 * {@code rootId} (first post in the chain). Storing both means loading a whole
 * thread is a single indexed query on {@code rootId} rather than a recursive
 * walk.
 */
@Document("posts")
@CompoundIndex(name = "idx_post_author_created", def = "{'author.actorId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_post_root_created", def = "{'rootId': 1, 'createdAt': 1}")
@CompoundIndex(name = "idx_post_hashtag_created", def = "{'hashtags': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Post extends BaseDocument implements Moderated {

	private Author author;

	/**
	 * Optional headline. Text posts rarely have one; video and gallery posts made
	 * from the studio almost always do, and the feed leads with it when present.
	 */
	private String title;

	private String text;

	@Builder.Default
	private List<MediaItem> media = new ArrayList<>();

	@Builder.Default
	private List<String> hashtags = new ArrayList<>();

	/** Usernames referenced with {@code @}, lower-cased. */
	@Builder.Default
	private List<String> mentions = new ArrayList<>();

	/** Extracted content words, used by search and the recommendation scorer. */
	@Builder.Default
	private List<String> keywords = new ArrayList<>();

	@Builder.Default
	private Visibility visibility = Visibility.PUBLIC;

	/** Set when the post was made inside a community channel. */
	@Indexed
	private String communityId;

	private String channelId;

	private String replyToId;

	@Indexed
	private String rootId;

	/** Points at the original post when this is a repost/quote. */
	private String repostOfId;

	@Builder.Default
	private long likeCount = 0;

	@Builder.Default
	private long dislikeCount = 0;

	@Builder.Default
	private long commentCount = 0;

	@Builder.Default
	private long replyCount = 0;

	@Builder.Default
	private long repostCount = 0;

	@Builder.Default
	private long viewCount = 0;

	@Builder.Default
	private long bookmarkCount = 0;

	@Builder.Default
	private long shareCount = 0;

	@Builder.Default
	private boolean edited = false;

	@Builder.Default
	private boolean pinned = false;

	/** Soft delete — threads keep their shape and moderation keeps its evidence. */
	@Builder.Default
	private boolean deleted = false;

	@Builder.Default
	private boolean flagged = false;

	@Builder.Default
	private double moderationScore = 0.0;

	@Builder.Default
	private List<String> moderationReasons = new ArrayList<>();
}
