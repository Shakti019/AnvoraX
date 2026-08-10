package com.anvorax.story.entity;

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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * An ephemeral story frame.
 *
 * <p>Expiry is a stored {@code expiresAt} filtered on read, not a Mongo TTL
 * index. A TTL index would physically delete the document, which would break
 * two things the product needs: highlights, which keep a frame alive past 24
 * hours, and moderation, which must still be able to review a reported story
 * after it has stopped being visible. Reaping is therefore a deliberate,
 * scheduled action rather than a side effect of the storage engine.
 */
@Document("stories")
@CompoundIndex(name = "idx_story_author_expiry", def = "{'author.actorId': 1, 'expiresAt': -1}")
@CompoundIndex(name = "idx_story_active", def = "{'deleted': 1, 'expiresAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Story extends BaseDocument implements Moderated {

	/** The product's promise: a story lives one day. */
	public static final long LIFETIME_HOURS = 24;

	private Author author;

	private String caption;

	private MediaItem media;

	/** Optional link-out sticker. */
	private String linkUrl;

	private String linkLabel;

	/** Hex background for text-only frames. */
	private String backgroundColor;

	@Builder.Default
	private Visibility visibility = Visibility.PUBLIC;

	/** Restricts the frame to the author's hand-picked close-friends list. */
	@Builder.Default
	private boolean closeFriendsOnly = false;

	@Builder.Default
	private boolean allowReplies = true;

	@Indexed
	private Instant expiresAt;

	/** Non-null once the frame has been saved into a highlight; it then outlives expiry. */
	@Indexed
	private String highlightId;

	@Builder.Default
	private long viewCount = 0;

	@Builder.Default
	private long likeCount = 0;

	@Builder.Default
	private long dislikeCount = 0;

	@Builder.Default
	private long commentCount = 0;

	@Builder.Default
	private long bookmarkCount = 0;

	@Builder.Default
	private long shareCount = 0;

	@Builder.Default
	private long replyCount = 0;

	@Builder.Default
	private boolean deleted = false;

	@Builder.Default
	private boolean flagged = false;

	@Builder.Default
	private double moderationScore = 0.0;

	@Builder.Default
	private List<String> moderationReasons = new ArrayList<>();

	public boolean isExpired() {
		return highlightId == null && expiresAt != null && expiresAt.isBefore(Instant.now());
	}
}
