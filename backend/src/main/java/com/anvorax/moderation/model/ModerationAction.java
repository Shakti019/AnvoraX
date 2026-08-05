package com.anvorax.moderation.model;

public enum ModerationAction {

	/** Publish normally. */
	ALLOW,

	/** Publish, but queue for human review and hold back from trending/recommendations. */
	FLAG,

	/** Refuse the write outright. */
	BLOCK
}
