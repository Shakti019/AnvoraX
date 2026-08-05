package com.anvorax.story.entity;

import com.anvorax.common.entity.BaseDocument;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * One viewer's record of having seen a story frame.
 *
 * <p>Stored per viewer rather than as a counter because "who watched my story"
 * is a headline feature — the author sees the list. The viewer is recorded as an
 * <em>actor</em> id, so someone browsing anonymously appears in that list under
 * their anonymous handle and nothing else.
 */
@Document("story_views")
@CompoundIndex(name = "idx_story_view_unique", def = "{'storyId': 1, 'viewerActorId': 1}", unique = true)
@CompoundIndex(name = "idx_story_view_listing", def = "{'storyId': 1, 'viewedAt': -1}")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoryView extends BaseDocument {

	private String storyId;

	private String viewerActorId;

	private String viewerHandle;

	@Builder.Default
	private boolean anonymousViewer = false;

	private Instant viewedAt;

	/** Set when the viewer tapped a reaction while watching. */
	private String reaction;
}
