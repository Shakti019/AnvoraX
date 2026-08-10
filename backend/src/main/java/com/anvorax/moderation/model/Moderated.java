package com.anvorax.moderation.model;

import java.util.List;

/**
 * Implemented by every content document that carries a moderation verdict, so
 * {@link ModerationVerdict#applyTo(Moderated)} can stamp one without each
 * content module repeating the same three assignments.
 */
public interface Moderated {

	void setFlagged(boolean flagged);

	void setModerationScore(double moderationScore);

	void setModerationReasons(List<String> moderationReasons);
}
