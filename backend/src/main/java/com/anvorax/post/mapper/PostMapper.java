package com.anvorax.post.mapper;

import com.anvorax.common.content.MediaAssembler;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.MediaItem;
import com.anvorax.engagement.service.EngagementService.ViewerState;
import com.anvorax.post.dto.PostResponse;
import com.anvorax.post.dto.PostType;
import com.anvorax.post.entity.Post;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PostMapper {

	private static final ViewerState NONE = new ViewerState(null, false);

	private final MediaAssembler mediaAssembler;

	public PostResponse toResponse(Post post, ViewerState viewerState, PostResponse repostOf, UUID viewerActorId) {
		ViewerState state = viewerState == null ? NONE : viewerState;
		// URLs are resolved fresh on every read, and the type is derived from the
		// result — so a post can never advertise a shape its media does not have.
		List<MediaItem> media = mediaAssembler.rehydrate(post.getMedia());
		return new PostResponse(
				post.getId(),
				AuthorView.from(post.getAuthor()),
				PostType.of(media, post.getRepostOfId(), post.getReplyToId()),
				post.isDeleted() ? null : post.getTitle(),
				post.isDeleted() ? null : post.getText(),
				media,
				post.getHashtags(),
				post.getMentions(),
				post.getVisibility(),
				post.getCommunityId(),
				post.getChannelId(),
				post.getReplyToId(),
				post.getRootId(),
				repostOf,
				post.getLikeCount(),
				post.getDislikeCount(),
				post.getCommentCount(),
				post.getReplyCount(),
				post.getRepostCount(),
				post.getViewCount(),
				post.getBookmarkCount(),
				post.isEdited(),
				post.isPinned(),
				post.isFlagged(),
				post.getCreatedAt(),
				post.getUpdatedAt(),
				state.liked(),
				state.reaction() != null && !state.liked(),
				state.bookmarked(),
				viewerActorId != null && post.getAuthor() != null
						&& viewerActorId.toString().equals(post.getAuthor().getActorId()));
	}
}
