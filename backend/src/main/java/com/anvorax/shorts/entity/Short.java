package com.anvorax.shorts.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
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
 * A short vertical video.
 *
 * <p>Kept in its own collection rather than as a flag on {@link
 * com.anvorax.video.entity.Video} because the two are read completely
 * differently: a long-form video is fetched one at a time by id, a short is
 * streamed as an endless ranked feed. Separate collections let each carry the
 * indexes its own access pattern needs, and stop the shorts feed scan from
 * paging through long-form documents it will always discard.
 *
 * <p>{@link #engagementScore} is denormalised so the feed can sort on an index
 * instead of computing a ranking expression over the whole collection.
 */
@Document("shorts")
@CompoundIndex(name = "idx_short_author_created", def = "{'author.actorId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_short_feed", def = "{'visibility': 1, 'deleted': 1, 'engagementScore': -1}")
@CompoundIndex(name = "idx_short_sound", def = "{'soundId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Short extends BaseDocument implements Moderated {

	/** Shorts longer than this are rejected at the service boundary. */
	public static final int MAX_DURATION_SECONDS = 180;

	private Author author;

	private String caption;

	private String videoKey;

	private String thumbnailKey;

	@Builder.Default
	private int duration = 0;

	private Long sizeBytes;

	@Builder.Default
	private List<String> hashtags = new ArrayList<>();

	@Builder.Default
	private List<String> mentions = new ArrayList<>();

	@Builder.Default
	private List<String> keywords = new ArrayList<>();

	/** Free-text audio attribution — "original sound - handle" or a track name. */
	@Indexed
	private String soundId;

	private String soundName;

	/** Set when this short was filmed as a response to another short. */
	@Indexed
	private String remixOfId;

	@Builder.Default
	private Visibility visibility = Visibility.PUBLIC;

	@Builder.Default
	private boolean allowRemix = true;

	@Builder.Default
	private boolean commentsEnabled = true;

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

	/** Denormalised so rendering a feed page never costs one count query per clip. */
	@Builder.Default
	private long remixCount = 0;

	/** Number of viewers who watched to the end — the strongest quality signal a short has. */
	@Builder.Default
	private long completionCount = 0;

	@Builder.Default
	private long watchTimeSeconds = 0;

	/** Denormalised ranking value; recomputed whenever engagement changes materially. */
	@Builder.Default
	private double engagementScore = 0.0;

	@Builder.Default
	private boolean deleted = false;

	@Builder.Default
	private boolean flagged = false;

	@Builder.Default
	private double moderationScore = 0.0;

	@Builder.Default
	private List<String> moderationReasons = new ArrayList<>();
}
