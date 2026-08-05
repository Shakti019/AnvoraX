package com.anvorax.common.content;

import com.anvorax.common.model.MediaItem;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Set;

/**
 * Single source of truth for "what kind of media is this file?".
 *
 * <p>Both the storage layer (which enforces a different size ceiling per kind)
 * and the read path (which tells the client whether to render an {@code <img>}
 * or a {@code <video>}) need this answer, and they must never disagree — a file
 * accepted as an image but served as a generic file renders as a broken tag.
 */
public final class MediaKinds {

	private static final Set<String> IMAGE = Set.of("jpg", "jpeg", "png", "gif", "webp", "avif", "bmp", "svg", "heic");
	private static final Set<String> VIDEO = Set.of("mp4", "webm", "mov", "mkv", "avi", "m4v");
	private static final Set<String> AUDIO = Set.of("mp3", "wav", "ogg", "m4a", "aac", "flac");

	private MediaKinds() {
	}

	/** Accepts either a storage key or an original filename. */
	public static MediaItem.Kind of(String nameOrKey) {
		String extension = extensionOf(nameOrKey);
		if (IMAGE.contains(extension)) {
			return MediaItem.Kind.IMAGE;
		}
		if (VIDEO.contains(extension)) {
			return MediaItem.Kind.VIDEO;
		}
		if (AUDIO.contains(extension)) {
			return MediaItem.Kind.AUDIO;
		}
		return MediaItem.Kind.FILE;
	}

	/** Lower-cased, punctuation-stripped extension, or an empty string. */
	public static String extensionOf(String nameOrKey) {
		String extension = StringUtils.getFilenameExtension(
				StringUtils.cleanPath(nameOrKey == null ? "" : nameOrKey));
		if (extension == null) {
			return "";
		}
		return extension.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
	}
}
