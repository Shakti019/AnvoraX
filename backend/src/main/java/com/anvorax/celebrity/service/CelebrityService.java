package com.anvorax.celebrity.service;

import com.anvorax.celebrity.config.CelebrityProperties;
import com.anvorax.celebrity.dto.CelebrityDtos.Badge;
import com.anvorax.celebrity.dto.CelebrityDtos.Board;
import com.anvorax.celebrity.dto.CelebrityDtos.Celebrity;
import com.anvorax.celebrity.dto.CelebrityDtos.Handover;
import com.anvorax.celebrity.dto.CelebrityDtos.Standing;
import com.anvorax.celebrity.repository.CelebrityReignRepository;
import com.anvorax.celebrity.service.CelebrityScoreEngine.Snapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The read side of the celebrity system.
 *
 * <p>Scoring is not cheap enough to run per request and not expensive enough to
 * need a job queue, so the result of the last pass is held in a single volatile
 * snapshot. Readers get it for the cost of a field read; the scheduler replaces
 * it wholesale. Nothing mutates a snapshot in place, so a reader can never see a
 * half-built board.
 *
 * <p>{@link #ensureFresh()} exists for two cases the scheduler does not cover:
 * the first request after a restart, and a scheduler that has stopped. It is
 * synchronised, so a burst of simultaneous first-requests produces exactly one
 * scoring pass.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CelebrityService {

	private final CelebrityScoreEngine engine;
	private final CelebrityReignRepository reignRepository;
	private final CelebrityProperties properties;

	private volatile Snapshot snapshot = Snapshot.empty();

	/** Forces a scoring pass and publishes the result. */
	public Snapshot refresh() {
		Snapshot computed = engine.recompute();
		snapshot = computed;
		return computed;
	}

	private synchronized void ensureFresh() {
		Snapshot current = snapshot;
		// Twice the refresh interval: fresh enough to be useful, loose enough that a
		// normal scheduled pass always wins the race and readers never pay for one.
		if (!current.stale(Instant.now(), properties.refreshMillis() * 2)) {
			return;
		}
		try {
			refresh();
		} catch (RuntimeException ex) {
			log.warn("Celebrity refresh failed, serving the previous board: {}", ex.toString());
		}
	}

	@Transactional(readOnly = true)
	public Board board() {
		ensureFresh();
		Snapshot current = snapshot;
		return new Board(current.celebrity(), current.standings(), handovers(), current.computedAt(),
				properties.windowHours(), properties.minScore(), properties.takeoverMargin());
	}

	public Celebrity current() {
		ensureFresh();
		return snapshot.celebrity();
	}

	public List<Standing> standings() {
		ensureFresh();
		return snapshot.standings();
	}

	/**
	 * What a profile page needs to decide whether to put on the crown.
	 *
	 * <p>Deliberately does not force a refresh: rendering somebody's profile is
	 * not a reason to re-score the platform, and a badge that is up to a couple of
	 * minutes stale is indistinguishable from a live one.
	 */
	public Badge badgeFor(UUID actorId) {
		if (actorId == null) {
			return Badge.NONE;
		}
		Snapshot current = snapshot;
		Celebrity celebrity = current.celebrity();
		boolean reigning = celebrity != null && actorId.toString().equals(celebrity.actor().actorId());
		Standing standing = current.byActor().get(actorId);

		if (!reigning && standing == null) {
			return Badge.NONE;
		}
		return new Badge(reigning,
				standing == null ? null : standing.rank(),
				reigning && standing == null ? celebrity.score() : standing.score(),
				standing == null ? celebrity.reason() : standing.reason(),
				reigning ? celebrity.crownedAt() : null);
	}

	/** The last few crownings — the "the crown moved" strip under the spotlight. */
	@Transactional(readOnly = true)
	public List<Handover> handovers() {
		return reignRepository.findTop12ByOrderByStartedAtDesc().stream()
				.map(reign -> new Handover(reign.getHandle(), reign.getDisplayName(), reign.getAvatarUrl(),
						Math.round(reign.getScore() * 10.0) / 10.0, reign.getReason(), reign.getStartedAt(),
						reign.getEndedAt(), reign.isReigning()))
				.toList();
	}
}
