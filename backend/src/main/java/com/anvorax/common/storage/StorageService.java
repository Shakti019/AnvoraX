package com.anvorax.common.storage;

import com.anvorax.common.model.MediaItem;
import org.springframework.web.multipart.MultipartFile;

/**
 * Media persistence, abstracted so the storage backend can change without
 * touching any content module.
 *
 * <p>Phase 1 ships {@link LocalStorageService}; the blueprint's MinIO (dev) and
 * S3 (production) adapters implement this same contract.
 */
public interface StorageService {

	/**
	 * @param folder logical bucket, e.g. {@code videos} or {@code avatars}
	 * @return a key that can later be handed to {@link #url(String)} or {@link #delete(String)}
	 */
	String store(MultipartFile file, String folder);

	/** Publicly reachable URL for a stored key. */
	String url(String key);

	void delete(String key);

	boolean exists(String key);

	/**
	 * Upload ceiling for a given kind, so clients can reject an oversized file
	 * before spending minutes uploading it.
	 */
	long maxBytesFor(MediaItem.Kind kind);
}
