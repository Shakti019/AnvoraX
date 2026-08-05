package com.anvorax.celebrity.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drives the scoring pass on a timer.
 *
 * <p>A separate component rather than a {@code @Scheduled} method on the service
 * for a concrete reason: the recompute is {@code @Transactional}, and a service
 * calling its own transactional method bypasses the proxy — the reign writes and
 * the signal purge would silently run without a transaction.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CelebrityScheduler {

	private final CelebrityService celebrityService;

	@Scheduled(fixedDelayString = "${anvorax.celebrity.refresh-millis:120000}", initialDelay = 15_000L)
	public void rescore() {
		try {
			celebrityService.refresh();
		} catch (RuntimeException ex) {
			// The previous board stays live; a failed pass must not take the crown down.
			log.warn("Scheduled celebrity pass failed: {}", ex.toString());
		}
	}
}
