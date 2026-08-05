package com.anvorax.video.entity;

import com.anvorax.common.entity.BaseDocument;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.Visibility;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * An ordered collection of videos. The order is the array order — playlists are
 * small enough that rewriting the array is cheaper than maintaining position
 * numbers in a join table.
 */
@Document("playlists")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Playlist extends BaseDocument {

	private Author author;

	@Indexed
	private String ownerActorId;

	private String title;

	private String description;

	@Builder.Default
	private List<String> videoIds = new ArrayList<>();

	private String thumbnailKey;

	@Builder.Default
	private Visibility visibility = Visibility.PUBLIC;

	@Builder.Default
	private boolean deleted = false;
}
