package com.anvorax.moderation.service;

import com.anvorax.common.exception.BusinessException;
import com.anvorax.moderation.model.ModerationVerdict;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * The single call a content module makes before persisting user text.
 *
 * <p>Returns the verdict so the caller can store the score and flag on the
 * document — a flagged item is still published, it just carries a marker that
 * search, trending and recommendations respect.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ModerationGate {

	private final ContentAnalyzer analyzer;

	public ModerationVerdict check(String... texts) {
		ModerationVerdict worst = ModerationVerdict.allow();
		for (String text : texts) {
			ModerationVerdict verdict = analyzer.analyze(text);
			if (verdict.score() > worst.score()) {
				worst = verdict;
			}
		}
		if (worst.blocked()) {
			log.info("Blocked a write: {}", worst.reasons());
			throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "CONTENT_BLOCKED",
					"This content violates the community guidelines: " + String.join(", ", worst.reasons()));
		}
		return worst;
	}
}
