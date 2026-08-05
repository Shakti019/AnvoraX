package com.anvorax.video.entity;

/**
 * Where an upload is in its lifecycle. Phase 1 has no transcoding worker, so a
 * new upload goes straight to {@link #READY}; the states exist now so the
 * client contract does not change when transcoding is introduced.
 */
public enum VideoStatus {
	UPLOADING,
	PROCESSING,
	READY,
	FAILED,
	REMOVED
}
