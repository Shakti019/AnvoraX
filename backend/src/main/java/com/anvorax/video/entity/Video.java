package com.anvorax.video.entity;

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
 * A long-form video.
 *
 * <p>Only the storage {@code videoKey} is persisted, never a URL — playback URLs
 * are derived on read so moving the media backend needs no data migration. The
 * file itself is served by the range-capable static handler on {@code /media},
 * which is what makes seeking work in the browser.
 */
@Document("videos")
@CompoundIndex(name = "idx_video_author_created", def = "{'author.actorId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_video_visibility_created", def = "{'visibility': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Video extends BaseDocument implements Moderated {

	private Author author;

	private String title;

	private String description;

	@Builder.Default
	private List<String> tags = new ArrayList<>();

	@Builder.Default
	private List<String> keywords = new ArrayList<>();

	@Indexed
	private String category;

	private String videoKey;

	private String thumbnailKey;

	/** Seconds. */
	@Builder.Default
	private int duration = 0;

	private Long sizeBytes;

	@Builder.Default
	private VideoStatus status = VideoStatus.READY;

	@Builder.Default
	private Visibility visibility = Visibility.PUBLIC;

	/** Subscriber-only content: the creator's monetisation lever. */
	@Builder.Default
	private boolean membersOnly = false;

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

	/** Total seconds watched across all viewers — the input to retention analytics. */
	@Builder.Default
	private long watchTimeSeconds = 0;

	@Builder.Default
	private boolean commentsEnabled = true;

	@Builder.Default
	private boolean deleted = false;

	@Builder.Default
	private boolean flagged = false;

	@Builder.Default
	private double moderationScore = 0.0;

	@Builder.Default
	private List<String> moderationReasons = new ArrayList<>();
}
