package com.anvorax.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One attached file on a piece of content.
 *
 * <p>Only the storage {@code key} is authoritative; {@code url} is a rendered
 * convenience that is recomputed whenever the storage backend changes, so
 * migrating from local disk to S3 does not require rewriting documents.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MediaItem {

	public enum Kind {
		IMAGE, VIDEO, AUDIO, FILE
	}

	private String key;

	private String url;

	private Kind kind;

	private String mimeType;

	private Long sizeBytes;

	private Integer width;

	private Integer height;

	/** Seconds, for video and audio. */
	private Integer duration;
}
