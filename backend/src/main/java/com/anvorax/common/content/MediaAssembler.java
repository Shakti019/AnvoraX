package com.anvorax.common.content;

import com.anvorax.common.model.MediaItem;
import com.anvorax.common.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Turns bare storage keys — what an upload endpoint hands back — into the
 * {@link MediaItem} records that content documents embed.
 *
 * <p>Keys are re-resolved to URLs on every read rather than persisted, so
 * changing {@code anvorax.storage.public-base-url} (or moving to S3) takes
 * effect immediately without a data migration.
 */
@Component
@RequiredArgsConstructor
public class MediaAssembler {

	private final StorageService storageService;

	public List<MediaItem> fromKeys(List<String> keys) {
		if (keys == null || keys.isEmpty()) {
			return List.of();
		}
		return keys.stream().filter(key -> key != null && !key.isBlank()).map(this::fromKey).toList();
	}

	public MediaItem fromKey(String key) {
		return MediaItem.builder()
				.key(key)
				.url(storageService.url(key))
				.kind(MediaKinds.of(key))
				.build();
	}

	/** Refreshes the {@code url} of already-stored items against the current backend. */
	public List<MediaItem> rehydrate(List<MediaItem> media) {
		if (media == null || media.isEmpty()) {
			return List.of();
		}
		return media.stream().peek(item -> item.setUrl(storageService.url(item.getKey()))).toList();
	}

}
