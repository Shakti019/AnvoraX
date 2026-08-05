package com.anvorax.post.dto;

import com.anvorax.common.model.Visibility;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * @param title optional headline, used by the studio for video and gallery posts
 * @param mediaKeys storage keys returned by the media upload endpoint
 * @param replyToId set to thread this post under another
 * @param repostOfId set to repost or quote an existing post
 */
public record CreatePostRequest(
		@Size(max = 150, message = "A title can be at most 150 characters") String title,
		@Size(max = 5000, message = "A post can be at most 5000 characters") String text,
		List<String> mediaKeys,
		Visibility visibility,
		String replyToId,
		String repostOfId,
		String communityId,
		String channelId) {
}
