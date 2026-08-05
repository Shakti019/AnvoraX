package com.anvorax.story.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

/** A named, permanent shelf of story frames pinned to a profile. */
@Document("story_highlights")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoryHighlight extends BaseDocument {

	private Author author;

	@Indexed
	private String ownerActorId;

	private String title;

	private String coverKey;

	@Builder.Default
	private List<String> storyIds = new ArrayList<>();

	@Builder.Default
	private boolean deleted = false;
}
