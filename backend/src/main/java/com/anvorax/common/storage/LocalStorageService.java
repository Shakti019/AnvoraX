package com.anvorax.common.storage;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.MediaItem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Writes uploads to the local filesystem. Adequate for development and single
 * node deployments; swap in an S3-backed {@link StorageService} for production.
 */
@Service
@ConditionalOnProperty(name = "anvorax.storage.provider", havingValue = "local", matchIfMissing = true)
@Slf4j
public class LocalStorageService implements StorageService {

	private final Path root;
	private final String publicBaseUrl;
	private final UploadRules.SizeLimits limits;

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
		this.limits = new UploadRules.SizeLimits(maxBytes, maxImageBytes, maxVideoBytes, maxAudioBytes);
	}

	@Override
	public long maxBytesFor(MediaItem.Kind kind) {
		return limits.maxBytesFor(kind);
	}

	@PostConstruct
	void ensureRootExists() throws IOException {
		Files.createDirectories(root);
		log.info("Media storage rooted at {}", root);
	}

	@Override
	public String store(MultipartFile file, String folder) {
		String key = UploadRules.key(folder, UploadRules.validate(file, limits));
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
}
