package com.anvorax.chat.entity;

import com.anvorax.common.entity.BaseDocument;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A chat thread.
 *
 * <p>Participants are stored as <em>actor</em> ids, so a conversation started
 * anonymously stays anonymous for its whole life — there is no field on this
 * document that could be joined back to an account.
 *
 * <p>{@link #lastMessagePreview} and {@link #lastReadAt} are denormalised
 * because the conversation list is the single most-hit read in a chat product:
 * rendering it must not require touching the message collection at all.
 */
@Document("conversations")
@CompoundIndex(name = "idx_conversation_participant", def = "{'participantActorIds': 1, 'lastMessageAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Conversation extends BaseDocument {

	public static final int MAX_PARTICIPANTS = 100;

	@Builder.Default
	private ConversationType type = ConversationType.DIRECT;

	/** Group name; null for direct threads, which are titled by the other person. */
	private String title;

	private String avatarKey;

	@Builder.Default
	private List<String> participantActorIds = new ArrayList<>();

	/** Snapshot of each participant's handle so the list renders without extra lookups. */
	@Builder.Default
	private List<Participant> participants = new ArrayList<>();

	/** Actor ids allowed to rename the group and remove members. */
	@Builder.Default
	private List<String> adminActorIds = new ArrayList<>();

	/**
	 * Deterministic hash of a direct pair's actor ids, uniquely indexed so two
	 * people cannot end up with two separate direct threads by racing.
	 */
	@Indexed(unique = true, sparse = true)
	private String directKey;

	private String lastMessageId;

	private String lastMessagePreview;

	private String lastMessageActorId;

	@Builder.Default
	private Instant lastMessageAt = Instant.now();

	/** actorId → when they last read. Drives unread badges without a per-user table. */
	@Builder.Default
	private Map<String, Instant> lastReadAt = new HashMap<>();

	/** Actor ids that have muted this thread. */
	@Builder.Default
	private List<String> mutedActorIds = new ArrayList<>();

	@Builder.Default
	private boolean deleted = false;

	@Getter
	@Setter
	@NoArgsConstructor
	@AllArgsConstructor
	@Builder
	public static class Participant {

		private String actorId;

		private String handle;

		private boolean anonymous;

		private Instant joinedAt;
	}
}
