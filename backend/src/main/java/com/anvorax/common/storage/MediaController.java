package com.anvorax.common.storage;

import com.anvorax.common.content.MediaKinds;
import com.anvorax.common.dto.ApiResponse;
import com.anvorax.common.model.MediaItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;

/**
 * Uploads are decoupled from content creation: the client uploads first, gets a
 * key back, then references that key when it creates the post, video or story.
 * That keeps a failed 500 MB upload from also losing the user's draft.
 */
@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
@Tag(name = "Media", description = "Direct file uploads")
public class MediaController {

	private final StorageService storageService;

	public record UploadedMedia(String key, String url, MediaItem.Kind kind, long sizeBytes, String contentType) {
	}

	/** The ceilings the client should enforce before starting an upload. */
	public record UploadLimits(long image, long video, long audio, long file) {
	}

	@PostMapping("/upload")
	@Operation(summary = "Upload one file and receive its storage key")
	public ResponseEntity<ApiResponse<UploadedMedia>> upload(@RequestParam("file") MultipartFile file,
			@RequestParam(defaultValue = "uploads") String folder) {
		return ResponseEntity.ok(ApiResponse.ok(describe(file, storageService.store(file, folder)), "Uploaded"));
	}

	@PostMapping("/upload/batch")
	@Operation(summary = "Upload several files at once")
	public ResponseEntity<ApiResponse<List<UploadedMedia>>> uploadBatch(
			@RequestParam("files") MultipartFile[] files,
			@RequestParam(defaultValue = "uploads") String folder) {
		List<UploadedMedia> uploaded = Arrays.stream(files)
				.map(file -> describe(file, storageService.store(file, folder)))
				.toList();
		return ResponseEntity.ok(ApiResponse.ok(uploaded, "Uploaded " + uploaded.size() + " files"));
	}

	@GetMapping("/limits")
	@Operation(summary = "Per-kind upload size ceilings in bytes")
	public ResponseEntity<ApiResponse<UploadLimits>> limits() {
		return ResponseEntity.ok(ApiResponse.ok(new UploadLimits(
				storageService.maxBytesFor(MediaItem.Kind.IMAGE),
				storageService.maxBytesFor(MediaItem.Kind.VIDEO),
				storageService.maxBytesFor(MediaItem.Kind.AUDIO),
				storageService.maxBytesFor(MediaItem.Kind.FILE)), "Upload limits"));
	}

	private UploadedMedia describe(MultipartFile file, String key) {
		return new UploadedMedia(key, storageService.url(key), MediaKinds.of(key), file.getSize(),
				file.getContentType());
	}
}
