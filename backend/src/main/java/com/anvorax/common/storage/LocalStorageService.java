package com.anvorax.common.storage;

import com.anvorax.common.content.MediaKinds;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.MediaItem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Writes uploads to the local filesystem. Adequate for development and single
 * node deployments; swap in an S3-backed {@link StorageService} for production.
 */
@Service
@ConditionalOnProperty(name = "anvorax.storage.provider", havingValue = "local", matchIfMissing = true)
@Slf4j
public class LocalStorageService implements StorageService {

	private static final DateTimeFormatter DATE_PREFIX = DateTimeFormatter.ofPattern("yyyy/MM/dd");

	private static final Set<String> BLOCKED_EXTENSIONS = Set.of(
			"exe", "dll", "bat", "cmd", "sh", "jar", "com", "scr", "msi", "ps1");

	private final Path root;
	private final String publicBaseUrl;
	private final long maxBytes;
	private final long maxImageBytes;
	private final long maxVideoBytes;
	private final long maxAudioBytes;

	public LocalStorageService(
			@Value("${anvorax.storage.local.root:./storage}") String root,
			@Value("${anvorax.storage.public-base-url:http://localhost:8080/media}") String publicBaseUrl,
			@Value("${anvorax.storage.max-file-size-bytes:524288000}") long maxBytes,
			@Value("${anvorax.storage.max-image-bytes:15728640}") long maxImageBytes,
			@Value("${anvorax.storage.max-video-bytes:524288000}") long maxVideoBytes,
			@Value("${anvorax.storage.max-audio-bytes:52428800}") long maxAudioBytes) {
		this.root = Path.of(root).toAbsolutePath().normalize();
		this.publicBaseUrl = publicBaseUrl.endsWith("/")
				? publicBaseUrl.substring(0, publicBaseUrl.length() - 1)
				: publicBaseUrl;
		this.maxBytes = maxBytes;
		this.maxImageBytes = maxImageBytes;
		this.maxVideoBytes = maxVideoBytes;
		this.maxAudioBytes = maxAudioBytes;
	}

	/**
	 * A 500 MB ceiling is right for a feature film upload and absurd for an
	 * avatar, so the limit that applies is the one for the file's kind.
	 */
	@Override
	public long maxBytesFor(MediaItem.Kind kind) {
		return switch (kind) {
			case IMAGE -> Math.min(maxImageBytes, maxBytes);
			case VIDEO -> Math.min(maxVideoBytes, maxBytes);
			case AUDIO -> Math.min(maxAudioBytes, maxBytes);
			default -> maxBytes;
		};
	}

	@PostConstruct
	void ensureRootExists() throws IOException {
		Files.createDirectories(root);
		log.info("Media storage rooted at {}", root);
	}

	@Override
	public String store(MultipartFile file, String folder) {
		if (file == null || file.isEmpty()) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Uploaded file is empty");
		}
		String extension = MediaKinds.extensionOf(file.getOriginalFilename());
		if (BLOCKED_EXTENSIONS.contains(extension)) {
			throw new BusinessException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "BLOCKED_FILE_TYPE",
					"Files of type ." + extension + " are not accepted");
		}

		MediaItem.Kind kind = MediaKinds.of(file.getOriginalFilename());
		long limit = maxBytesFor(kind);
		if (file.getSize() > limit) {
			throw new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE",
					"%s files are limited to %d MB — this one is %d MB".formatted(
							kind.name().toLowerCase(Locale.ROOT),
							limit / (1024 * 1024),
							Math.max(1, file.getSize() / (1024 * 1024))));
		}

		// Date-sharded so a single directory never accumulates millions of entries.
		// The extension is kept because the read path infers the media kind from it.
		String key = "%s/%s/%s%s".formatted(
				sanitiseFolder(folder),
				LocalDate.now().format(DATE_PREFIX),
				UUID.randomUUID().toString().replace("-", ""),
				extension.isEmpty() ? "" : "." + extension);

		Path destination = resolveWithinRoot(key);
		try {
			Files.createDirectories(destination.getParent());
			try (InputStream in = file.getInputStream()) {
				Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException ex) {
			throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_WRITE_FAILED",
					"Could not store the uploaded file");
		}
		return key;
	}

	@Override
	public String url(String key) {
		return key == null ? null : publicBaseUrl + "/" + key;
	}

	@Override
	public void delete(String key) {
		try {
			Files.deleteIfExists(resolveWithinRoot(key));
		} catch (IOException ex) {
			log.warn("Could not delete media {}: {}", key, ex.getMessage());
		}
	}

	@Override
	public boolean exists(String key) {
		return key != null && Files.exists(resolveWithinRoot(key));
	}

	/** Guards against {@code ../} traversal in a caller-supplied key. */
	private Path resolveWithinRoot(String key) {
		Path resolved = root.resolve(key).normalize();
		if (!resolved.startsWith(root)) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Invalid storage key");
		}
		return resolved;
	}

	private String sanitiseFolder(String folder) {
		String cleaned = folder == null ? "" : folder.replaceAll("[^a-zA-Z0-9-_]", "");
		return cleaned.isBlank() ? "misc" : cleaned;
	}

}
