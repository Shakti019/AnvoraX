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
 * A private save. Bookmarks are keyed to the real account rather than the
 * acting identity — they are never shown to anyone else, and keeping one list
 * means a user does not lose their saves when they switch modes.
 */
@Entity
@Table(name = "bookmarks",
		uniqueConstraints = @UniqueConstraint(name = "uk_bookmark",
				columnNames = {"user_id", "content_type", "content_id"}),
		indexes = @Index(name = "idx_bookmark_user", columnList = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Bookmark extends BaseEntity {

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "content_type", nullable = false, length = 20)
	private ContentType contentType;

	@Column(name = "content_id", nullable = false, length = 64)
	private String contentId;

	/** Free-form folder name, defaulting to {@code Watch later}. */
	@Column(name = "collection_name", length = 60)
	@Builder.Default
	private String collectionName = "Saved";
}
