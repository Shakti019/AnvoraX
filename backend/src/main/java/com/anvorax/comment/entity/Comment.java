package com.anvorax.comment.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.ContentType;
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
 * A comment on any content type.
 *
 * <p>Replies form a tree, but it is stored flat: {@code parentCommentId} is the
 * immediate parent and {@code rootCommentId} is the top-level comment the whole
 * subtree hangs from. Threads are therefore fetched with one indexed query and
 * assembled in memory, which is far cheaper than a recursive lookup per level.
 *
 * <p>{@code depth} is capped on write so a reply chain cannot be nested without
 * limit — deep chains are unreadable and make the assembly step unbounded.
 */
@Document("comments")
@CompoundIndex(name = "idx_comment_target", def = "{'targetType': 1, 'targetId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_comment_root", def = "{'rootCommentId': 1, 'createdAt': 1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Comment extends BaseDocument implements Moderated {

	public static final int MAX_DEPTH = 5;

	private Author author;

	private ContentType targetType;

	@Indexed
	private String targetId;

	private String text;

	private String parentCommentId;

	@Indexed
	private String rootCommentId;

	@Builder.Default
	private int depth = 0;

	@Builder.Default
	private List<String> mentions = new ArrayList<>();

	@Builder.Default
	private long likeCount = 0;

	@Builder.Default
	private long dislikeCount = 0;

	@Builder.Default
	private long replyCount = 0;

	/** Creators can pin one comment on their own content. */
	@Builder.Default
	private boolean pinned = false;

	@Builder.Default
	private boolean edited = false;

	@Builder.Default
	private boolean deleted = false;

	@Builder.Default
	private boolean flagged = false;

	@Builder.Default
	private double moderationScore = 0.0;

	@Builder.Default
	private List<String> moderationReasons = new ArrayList<>();
}
