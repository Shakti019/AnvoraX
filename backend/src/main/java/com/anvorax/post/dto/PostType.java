package com.anvorax.post.dto;

import com.anvorax.common.model.MediaItem;

import java.util.List;

/**
 * How a post should be presented. Derived on read from what the post actually
 * contains rather than stored, so an edit that adds or removes media can never
 * leave the stored type lying about the payload.
 */
public enum PostType {

	TEXT,
	IMAGE,
	GALLERY,
	VIDEO,
	AUDIO,
	REPOST,
	REPLY;

	public static PostType of(List<MediaItem> media, String repostOfId, String replyToId) {
		if (media != null && !media.isEmpty()) {
			// A mixed carousel leads with whatever its first slide is — that is the
			// tile the feed renders, so that is the type the client should switch on.
			MediaItem first = media.get(0);
			MediaItem.Kind kind = first == null ? null : first.getKind();
			if (kind == MediaItem.Kind.VIDEO) {
				return VIDEO;
			}
			if (kind == MediaItem.Kind.AUDIO) {
				return AUDIO;
			}
			return media.size() > 1 ? GALLERY : IMAGE;
		}
		if (repostOfId != null && !repostOfId.isBlank()) {
			return REPOST;
		}
		if (replyToId != null && !replyToId.isBlank()) {
			return REPLY;
		}
		return TEXT;
	}
}
