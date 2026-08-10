package com.anvorax.common.storage;

import com.anvorax.common.content.MediaKinds;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.MediaItem;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * The provider-independent half of an upload: what is accepted, how large it may
 * be, and what its key looks like.
 *
 * <p>Every {@link StorageService} implementation has to answer those questions
 * identically — a file the local adapter rejects must not sneak in through the
 * Cloudinary adapter — so the rules live here rather than in each adapter.
 */
public final class UploadRules {

	/** Executable payloads, refused regardless of the size ceilings. */
	private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
			"exe", "dll", "bat", "cmd", "sh", "jar", "com", "scr", "msi", "ps1");

	private static final DateTimeFormatter DATE_PREFIX = DateTimeFormatter.ofPattern("yyyy/MM/dd");

	private UploadRules() {
	}

	/**
	 * Per-kind upload ceilings. A 500 MB limit is right for a feature film and
	 * absurd for an avatar, so the limit that applies is the one for the file's
	 * kind, capped by the global maximum.
	 */
	public record SizeLimits(long maxBytes, long maxImageBytes, long maxVideoBytes, long maxAudioBytes) {

		public long maxBytesFor(MediaItem.Kind kind) {
			return switch (kind) {
				case IMAGE -> Math.min(maxImageBytes, maxBytes);
				case VIDEO -> Math.min(maxVideoBytes, maxBytes);
				case AUDIO -> Math.min(maxAudioBytes, maxBytes);
				default -> maxBytes;
			};
		}
	}

	/**
	 * Rejects empty, blocked and oversized uploads.
	 *
	 * @return the file's normalised extension, which callers need for the key
	 */
	public static String validate(MultipartFile file, SizeLimits limits) {
		if (file == null || file.isEmpty()) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded file is empty");
		}
		String extension = MediaKinds.extensionOf(file.getOriginalFilename());
		if (BLOCKED_EXTENSIONS.contains(extension)) {
			throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "BLOCKED_FILE_TYPE",
					"Files of type ." + extension + " are not accepted");
		}

		MediaItem.Kind kind = MediaKinds.of(file.getOriginalFilename());
		long limit = limits.maxBytesFor(kind);
		if (file.getSize() > limit) {
			throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE",
					"%s files are limited to %d MB — this one is %d MB".formatted(
							kind.name().toLowerCase(Locale.ROOT),
							limit / (1024 * 1024),
							Math.max(1, file.getSize() / (1024 * 1024))));
		}
		return extension;
	}

	/** A single flat folder name — no separators, so no caller can nest or escape. */
	public static String sanitiseFolder(String folder) {
		return blankToMisc(folder == null ? "" : folder.replaceAll("[^a-zA-Z0-9-_]", ""));
	}

	/** As {@link #sanitiseFolder(String)}, but keeps {@code /} for providers with nested folders. */
	public static String sanitiseFolderPath(String folder) {
		return blankToMisc(folder == null ? "" : folder.replaceAll("[^a-zA-Z0-9-_/]", ""));
	}

	/** Date shard, so a single directory never accumulates millions of entries. */
	public static String datePath() {
		return LocalDate.now().format(DATE_PREFIX);
	}

	/**
	 * A random, date-sharded key. The extension is kept because the read path
	 * infers the media kind from it.
	 */
	public static String key(String folder, String extension) {
		return "%s/%s/%s%s".formatted(
				sanitiseFolder(folder),
				datePath(),
				UUID.randomUUID().toString().replace("-", ""),
				extension == null || extension.isEmpty() ? "" : "." + extension);
	}

	private static String blankToMisc(String cleaned) {
		return cleaned.isBlank() ? "misc" : cleaned;
	}
}
