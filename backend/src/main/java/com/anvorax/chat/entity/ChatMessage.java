package com.anvorax.chat.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.MediaItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One message.
 *
 * <p>Deleting is a tombstone rather than a removal: a thread with holes in it is
 * confusing, and moderation still needs the evidence when a message is reported.
 */
@Document("chat_messages")
@CompoundIndex(name = "idx_message_thread", def = "{'conversationId': 1, 'createdAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessage extends BaseDocument {

	private String conversationId;

	private Author author;

	private String text;

	@Builder.Default
	private List<MediaItem> media = new ArrayList<>();

	/** Set when this message quotes another in the same thread. */
	private String replyToMessageId;

	private String replyToPreview;

	/** Actor ids that have read this specific message — used for read receipts. */
	@Builder.Default
	private List<String> readByActorIds = new ArrayList<>();

	/** emoji → actor ids. */
	@Builder.Default
	private Map<String, List<String>> reactions = new HashMap<>();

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

	// Counters the shared ContentIndex expects to find on any content document.
	@Builder.Default
	private long likeCount = 0;

	@Builder.Default
	private long dislikeCount = 0;

	@Builder.Default
	private long bookmarkCount = 0;
}
