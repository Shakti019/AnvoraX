package com.anvorax.engagement.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.common.model.ContentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * One actor's like or dislike on one piece of content.
 *
 * <p>{@code actorId} is intentionally not a foreign key to {@code users}: in
 * anonymous mode it holds an anonymous identity id instead. A FK would force
 * every reaction to name a real account, which is exactly what anonymous mode
 * must avoid.
 */
@Entity
@Table(name = "reactions",
		uniqueConstraints = @UniqueConstraint(name = "uk_reaction",
				columnNames = {"actor_id", "content_type", "content_id"}),
		indexes = {
				@Index(name = "idx_reaction_content", columnList = "content_type,content_id"),
				@Index(name = "idx_reaction_actor", columnList = "actor_id")
		})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reaction extends BaseEntity {

	@Column(name = "actor_id", nullable = false)
	private UUID actorId;

	/** The real account behind the actor, so a user can see their own history in either mode. */
	@Column(name = "owner_user_id", nullable = false)
	private UUID ownerUserId;

	@Enumerated(EnumType.STRING)
	@Column(name = "content_type", nullable = false, length = 20)
	private ContentType contentType;

	@Column(name = "content_id", nullable = false, length = 64)
	private String contentId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ReactionType type;
}
