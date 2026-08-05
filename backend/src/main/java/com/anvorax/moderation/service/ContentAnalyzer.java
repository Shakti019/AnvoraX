package com.anvorax.moderation.service;

import com.anvorax.moderation.model.ModerationVerdict;

/**
 * The seam between AnvoraX and whatever is scoring content today.
 *
 * <p>Phase 1 ships {@link HeuristicContentAnalyzer}. The blueprint's AI phase
 * replaces it with a model-backed implementation — same contract, so no content
 * module changes.
 */
public interface ContentAnalyzer {

	ModerationVerdict analyze(String text);
}
