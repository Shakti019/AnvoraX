package com.anvorax.moderation.model;

import java.util.List;

/**
 * @param score 0.0 (clean) to 1.0 (certainly violating)
 * @param reasons machine-readable labels, e.g. {@code TOXICITY}, {@code SPAM_LINKS}
 */
public record ModerationVerdict(ModerationAction action, double score, List<String> reasons) {

	public static ModerationVerdict allow() {
		return new ModerationVerdict(ModerationAction.ALLOW, 0.0, List.of());
	}

	public boolean blocked() {
		return action == ModerationAction.BLOCK;
	}

	public boolean flagged() {
		return action == ModerationAction.FLAG;
	}
}
