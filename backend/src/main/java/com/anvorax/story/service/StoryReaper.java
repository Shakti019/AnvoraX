package com.anvorax.story.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sweeps expired story frames.
 *
 * <p>Expiry is enforced on read regardless, so this job is about reclaiming
 * storage rather than about correctness — if it never ran, no expired frame
 * would still be visible.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StoryReaper {

	private static final int BATCH_SIZE = 200;

	private final StoryService storyService;

	@Scheduled(fixedDelay = 15 * 60 * 1000L, initialDelay = 60 * 1000L)
	public void reap() {
		try {
			int reaped = storyService.reapExpired(BATCH_SIZE);
			if (reaped > 0) {
				log.info("Reaped {} expired stories", reaped);
			}
		} catch (RuntimeException ex) {
			// A failed sweep must not kill the scheduler thread; the next tick retries.
			log.warn("Story reap failed: {}", ex.getMessage());
		}
	}
}
