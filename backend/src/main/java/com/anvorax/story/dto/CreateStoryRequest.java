package com.anvorax.story.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.Size;

public record CreateStoryRequest(
		@Size(max = 500) String caption,
		/** The uploaded image or clip. Optional only for a text-only frame with a background colour. */
		String mediaKey,
		@Size(max = 500) String linkUrl,
		@Size(max = 40) String linkLabel,
		@Size(max = 9) String backgroundColor,
		Visibility visibility,
		Boolean closeFriendsOnly,
		Boolean allowReplies) {
}
