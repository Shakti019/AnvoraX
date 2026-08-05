package com.anvorax.celebrity.service;

import com.anvorax.celebrity.config.CelebrityProperties;
import com.anvorax.celebrity.dto.CelebrityDtos.Celebrity;
import com.anvorax.celebrity.dto.CelebrityDtos.Standing;
import com.anvorax.celebrity.entity.CelebrityReign;
import com.anvorax.celebrity.entity.EngagementSignal;
import com.anvorax.celebrity.repository.CelebrityReignRepository;
import com.anvorax.celebrity.repository.EngagementSignalRepository;
import com.anvorax.common.content.ContentIndex;
import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.ContentType;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.identity.service.ActorResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The scoring pass: read the window, rank the platform, move the crown.
 *
 * <h2>The formula</h2>
 *
 * <pre>
 *   base   = Σ  weight(signal) · 0.5^(ageHours / halfLife)
 *   reach  = 1 + log10(1 + distinctSupporters) / 2
 *   score  = base · reach
 * </pre>
 *
 * <p>Decay is what makes the crown feel alive: without it a post that peaked 23
 * hours ago would outrank one going off right now, and the spotlight would
 * always be pointed slightly at yesterday. The half-life means a like is worth
 * half as much twelve hours later and drops out of the window entirely at
 * twenty-four.
 *
 * <p>{@code reach} is deliberately logarithmic. Multiplying by the raw supporter
 * count would make breadth the only thing that mattered; taking the log means
 * going from 10 fans to 100 is a real jump, and 100 to 1000 is the same jump
 * again, while a single very enthusiastic account still cannot manufacture a
 * celebrity.
 *
 * <h2>Who is eligible</h2>
 *
 * <p>Only public identities. The whole point of the feature is to put a face and
 * a profile in the spotlight, and an anonymous handle has neither — surfacing
 * one would also quietly tie a pseudonym to a visible engagement pattern, which
 * is exactly what the Dual Identity System exists to prevent. Anonymous
 * creators still earn signals; they just are not crowned.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CelebrityScoreEngine {

	private final EngagementSignalRepository signalRepository;
	private final CelebrityReignRepository reignRepository;
	private final ActorResolver actorResolver;
	private final ContentIndex contentIndex;
	private final CelebrityProperties properties;

	/** An immutable view of one scoring pass, cached and served to readers. */
	public record Snapshot(Instant computedAt, Celebrity celebrity, List<Standing> standings,
			Map<UUID, Standing> byActor) {

		public static Snapshot empty() {
			return new Snapshot(null, null, List.of(), Map.of());
		}

		public boolean stale(Instant now, long maxAgeMillis) {
			return computedAt == null || Duration.between(computedAt, now).toMillis() > maxAgeMillis;
		}
	}

	@Transactional
	public Snapshot recompute() {
		Instant now = Instant.now();
		Instant since = now.minus(Duration.ofHours(properties.windowHours()));

		List<EngagementSignal> signals = signalRepository.window(since,
				PageRequest.of(0, properties.maxSignals()));
		long available = signalRepository.countByOccurredAtGreaterThanEqual(since);
		if (available > signals.size()) {
			// Say so rather than silently scoring a fraction of the window.
			log.warn("Celebrity pass scored {} of {} signals in the window; raise anvorax.celebrity.max-signals",
					signals.size(), available);
		}

		List<Candidate> candidates = rank(tally(signals, now));
		CelebrityReign reign = applyCrown(candidates, now);

		UUID crowned = reign == null ? null : reign.getActorId();
		List<Standing> standings = new ArrayList<>(candidates.size());
		Map<UUID, Standing> byActor = new HashMap<>();
		for (int i = 0; i < candidates.size(); i++) {
			Standing standing = candidates.get(i).toStanding(i + 1, candidates.get(i).actorId.equals(crowned));
			standings.add(standing);
			byActor.put(candidates.get(i).actorId, standing);
		}

		purge(now);
		return new Snapshot(now, toCelebrity(reign, now), List.copyOf(standings), Map.copyOf(byActor));
	}

	// ---------------------------------------------------------------- tallying

	private Map<UUID, Tally> tally(List<EngagementSignal> signals, Instant now) {
		double halfLife = properties.halfLifeHours();
		Map<UUID, Tally> tallies = new HashMap<>();
		for (EngagementSignal signal : signals) {
			UUID owner = signal.getOwnerActorId();
			if (owner == null || signal.getSignal() == null || signal.getOccurredAt() == null) {
				continue;
			}
			double ageHours = Math.max(0, Duration.between(signal.getOccurredAt(), now).toMillis()) / 3_600_000.0;
			double value = signal.getSignal().weight() * Math.pow(0.5, ageHours / halfLife);

			Tally tally = tallies.computeIfAbsent(owner, key -> new Tally());
			tally.base += value;
			switch (signal.getSignal()) {
				case LIKE -> tally.likes++;
				case COMMENT -> tally.comments++;
				case VIEW -> tally.views++;
				case FOLLOW, SUBSCRIBE -> tally.followers++;
			}
			if (signal.getSourceActorId() != null) {
				tally.supporters.add(signal.getSourceActorId());
			}
			if (signal.getContentId() != null && signal.getContentType() != ContentType.USER) {
				tally.content
						.computeIfAbsent(signal.getContentId(),
								key -> new ContentTally(signal.getContentType(), key))
						.score += value;
			}
		}
		return tallies;
	}

	private List<Candidate> rank(Map<UUID, Tally> tallies) {
		// Resolve more rows than the board needs: anonymous and deleted actors are
		// dropped here, and without headroom a board of ten could come back short.
		int probe = Math.max(properties.boardSize() * 3, properties.boardSize() + 10);
		List<Map.Entry<UUID, Tally>> ordered = tallies.entrySet().stream()
				.sorted(Comparator.comparingDouble((Map.Entry<UUID, Tally> entry) -> entry.getValue().score())
						.reversed())
				.limit(probe)
				.toList();

		List<Candidate> candidates = new ArrayList<>();
		for (Map.Entry<UUID, Tally> entry : ordered) {
			if (candidates.size() >= properties.boardSize()) {
				break;
			}
			Optional<ActorResolver.ActorView> resolved = actorResolver.describe(entry.getKey());
			if (resolved.isEmpty() || resolved.get().mode() != IdentityMode.PUBLIC) {
				continue;
			}
			candidates.add(build(entry.getKey(), resolved.get(), entry.getValue()));
		}
		return candidates;
	}

	private Candidate build(UUID actorId, ActorResolver.ActorView view, Tally tally) {
		Candidate candidate = new Candidate();
		candidate.actorId = actorId;
		candidate.actor = new AuthorView(actorId.toString(), view.handle(), view.displayName(), view.avatarUrl(),
				view.mode() == IdentityMode.ANONYMOUS);
		candidate.score = round(tally.score());
		candidate.likes = tally.likes;
		candidate.comments = tally.comments;
		candidate.views = tally.views;
		candidate.followers = tally.followers;
		candidate.supporters = tally.supporters.size();

		tally.content.values().stream()
				.max(Comparator.comparingDouble(content -> content.score))
				.ifPresent(top -> {
					candidate.topContentType = top.type;
					candidate.topContentId = top.contentId;
					candidate.topContentTitle = titleOf(top.type, top.contentId);
				});
		candidate.reason = reasonFor(candidate);
		return candidate;
	}

	// ------------------------------------------------------------- the handover

	/**
	 * Decides who wears the crown after this pass.
	 *
	 * <p>Three rules, in order: nobody is crowned below {@code minScore}; the
	 * incumbent keeps the crown unless a challenger clears them by
	 * {@code takeoverMargin}; and whoever holds it has their live numbers
	 * refreshed so the badge never shows a figure from an hour ago.
	 *
	 * <p>The margin is the part that matters in practice. Two creators trading
	 * places by one like every two minutes would produce a crown that means
	 * nothing and a notification stream nobody wants; requiring a clear 10% lead
	 * makes a handover an event.
	 */
	private CelebrityReign applyCrown(List<Candidate> candidates, Instant now) {
		List<CelebrityReign> flagged = reignRepository.findByReigningTrue();
		CelebrityReign incumbent = flagged.stream()
				.max(Comparator.comparing(CelebrityReign::getStartedAt))
				.orElse(null);
		// A crash between the two writes of a handover could leave two rows flagged.
		flagged.stream().filter(reign -> reign != incumbent).forEach(reign -> close(reign, now));

		Candidate leader = candidates.isEmpty() ? null : candidates.get(0);
		double runnerUp = candidates.size() > 1 ? candidates.get(1).score : 0;

		if (leader == null || leader.score < properties.minScore()) {
			if (incumbent != null) {
				log.info("Celebrity crown vacated — no creator cleared the {} point floor", properties.minScore());
				close(incumbent, now);
			}
			return null;
		}

		if (incumbent != null && incumbent.getActorId().equals(leader.actorId)) {
			return reignRepository.save(refresh(incumbent, leader, runnerUp));
		}

		double incumbentScore = incumbent == null ? 0 : candidates.stream()
				.filter(candidate -> candidate.actorId.equals(incumbent.getActorId()))
				.mapToDouble(candidate -> candidate.score)
				.findFirst()
				.orElse(0);

		if (incumbent != null && leader.score < incumbentScore * properties.takeoverMargin()) {
			// Close, but not clear. The incumbent holds and keeps live numbers.
			Candidate held = candidates.stream()
					.filter(candidate -> candidate.actorId.equals(incumbent.getActorId()))
					.findFirst()
					.orElse(null);
			return reignRepository.save(held == null ? incumbent : refresh(incumbent, held, leader.score));
		}

		if (incumbent != null) {
			close(incumbent, now);
			log.info("Celebrity crown moves from @{} ({}) to @{} ({})", incumbent.getHandle(),
					round(incumbentScore), leader.actor.handle(), leader.score);
		} else {
			log.info("Celebrity crown awarded to @{} ({})", leader.actor.handle(), leader.score);
		}

		CelebrityReign crowned = CelebrityReign.builder()
				.actorId(leader.actorId)
				.handle(leader.actor.handle())
				.displayName(leader.actor.displayName())
				.avatarUrl(leader.actor.avatarUrl())
				.score(leader.score)
				.runnerUpScore(round(runnerUp))
				.peakScore(leader.score)
				.likeCount(leader.likes)
				.commentCount(leader.comments)
				.viewCount(leader.views)
				.followerCount(leader.followers)
				.supporterCount(leader.supporters)
				.topContentType(leader.topContentType)
				.topContentId(leader.topContentId)
				.topContentTitle(leader.topContentTitle)
				.reason(leader.reason)
				.startedAt(now)
				.reigning(true)
				.previousActorId(incumbent == null ? null : incumbent.getActorId())
				.previousHandle(incumbent == null ? null : incumbent.getHandle())
				.build();
		return reignRepository.save(crowned);
	}

	private CelebrityReign refresh(CelebrityReign reign, Candidate candidate, double runnerUp) {
		reign.setHandle(candidate.actor.handle());
		reign.setDisplayName(candidate.actor.displayName());
		reign.setAvatarUrl(candidate.actor.avatarUrl());
		reign.setScore(candidate.score);
		reign.setRunnerUpScore(round(runnerUp));
		reign.setPeakScore(Math.max(reign.getPeakScore(), candidate.score));
		reign.setLikeCount(candidate.likes);
		reign.setCommentCount(candidate.comments);
		reign.setViewCount(candidate.views);
		reign.setFollowerCount(candidate.followers);
		reign.setSupporterCount(candidate.supporters);
		reign.setTopContentType(candidate.topContentType);
		reign.setTopContentId(candidate.topContentId);
		reign.setTopContentTitle(candidate.topContentTitle);
		reign.setReason(candidate.reason);
		return reign;
	}

	private void close(CelebrityReign reign, Instant now) {
		reign.setReigning(false);
		reign.setEndedAt(now);
		reignRepository.save(reign);
	}

	private void purge(Instant now) {
		try {
			int removed = signalRepository.purgeBefore(now.minus(Duration.ofHours(properties.retentionHours())));
			if (removed > 0) {
				log.debug("Purged {} expired celebrity signals", removed);
			}
		} catch (RuntimeException ex) {
			log.warn("Celebrity signal purge failed: {}", ex.toString());
		}
	}

	// -------------------------------------------------------------- rendering

	private Celebrity toCelebrity(CelebrityReign reign, Instant now) {
		if (reign == null) {
			return null;
		}
		return new Celebrity(
				new AuthorView(reign.getActorId().toString(), reign.getHandle(), reign.getDisplayName(),
						reign.getAvatarUrl(), false),
				round(reign.getScore()),
				round(reign.getRunnerUpScore()),
				round(reign.getPeakScore()),
				round(reign.getScore() - reign.getRunnerUpScore()),
				reign.getLikeCount(),
				reign.getCommentCount(),
				reign.getViewCount(),
				reign.getFollowerCount(),
				reign.getSupporterCount(),
				reign.getTopContentType(),
				reign.getTopContentId(),
				reign.getTopContentTitle(),
				reign.getReason(),
				highlightFor(reign),
				reign.getStartedAt(),
				Math.max(0, Duration.between(reign.getStartedAt(), now).toMinutes()),
				reign.getPreviousHandle());
	}

	private String highlightFor(CelebrityReign reign) {
		if (reign.getTopContentTitle() == null || reign.getTopContentTitle().isBlank()) {
			return null;
		}
		return "Top " + label(reign.getTopContentType()) + ": “" + reign.getTopContentTitle() + "”";
	}

	private String reasonFor(Candidate candidate) {
		List<String> parts = new ArrayList<>(3);
		if (candidate.likes > 0) {
			parts.add(compact(candidate.likes) + (candidate.likes == 1 ? " like" : " likes"));
		}
		if (candidate.comments > 0) {
			parts.add(compact(candidate.comments) + (candidate.comments == 1 ? " comment" : " comments"));
		}
		if (candidate.followers > 0) {
			parts.add(compact(candidate.followers) + " new " + (candidate.followers == 1 ? "follower" : "followers"));
		}
		if (parts.size() < 2 && candidate.views > 0) {
			parts.add(compact(candidate.views) + (candidate.views == 1 ? " view" : " views"));
		}
		String window = "in the last " + properties.windowHours() + " hours";
		if (parts.isEmpty()) {
			return "Trending across AnvoraX " + window;
		}
		String supporters = candidate.supporters > 0
				? " from " + compact(candidate.supporters) + (candidate.supporters == 1 ? " person" : " people")
				: "";
		return join(parts) + supporters + " " + window;
	}

	/** Pulls whatever the content type calls its headline, for the highlight line. */
	private String titleOf(ContentType type, String contentId) {
		if (type == null || contentId == null) {
			return null;
		}
		try {
			return contentIndex.findRaw(type, contentId)
					.filter(document -> !Boolean.TRUE.equals(document.getBoolean("deleted")))
					.map(document -> firstNonBlank(document.getString("title"), document.getString("caption"),
							document.getString("text")))
					.map(CelebrityScoreEngine::trim)
					.orElse(null);
		} catch (RuntimeException ex) {
			// A missing document is not a reason to abandon the whole scoring pass.
			log.debug("Could not read title for {} {}: {}", type, contentId, ex.toString());
			return null;
		}
	}

	private static String firstNonBlank(String... values) {
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				return value;
			}
		}
		return null;
	}

	private static String trim(String value) {
		String single = value.replaceAll("\\s+", " ").trim();
		return single.length() <= 90 ? single : single.substring(0, 87).trim() + "…";
	}

	private static String join(List<String> parts) {
		if (parts.size() == 1) {
			return parts.get(0);
		}
		return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
	}

	static String compact(long value) {
		if (value < 1000) {
			return Long.toString(value);
		}
		if (value < 1_000_000) {
			return strip(value / 1000.0) + "K";
		}
		return strip(value / 1_000_000.0) + "M";
	}

	private static String strip(double value) {
		String text = String.format(Locale.ROOT, "%.1f", value);
		return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
	}

	static String label(ContentType type) {
		if (type == null) {
			return "post";
		}
		return switch (type) {
			case VIDEO -> "video";
			case SHORT -> "short";
			case POST -> "post";
			case STORY -> "story";
			case COMMENT -> "comment";
			case CHAT_MESSAGE -> "message";
			case USER -> "profile";
		};
	}

	private static double round(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	// --------------------------------------------------------- working records

	private static final class Tally {

		double base;
		long likes;
		long comments;
		long views;
		long followers;
		final Set<UUID> supporters = new HashSet<>();
		final Map<String, ContentTally> content = new LinkedHashMap<>();

		double score() {
			return base * (1 + Math.log10(1 + supporters.size()) / 2.0);
		}
	}

	private static final class ContentTally {

		final ContentType type;
		final String contentId;
		double score;

		ContentTally(ContentType type, String contentId) {
			this.type = type;
			this.contentId = contentId;
		}
	}

	private static final class Candidate {

		UUID actorId;
		AuthorView actor;
		double score;
		long likes;
		long comments;
		long views;
		long followers;
		long supporters;
		ContentType topContentType;
		String topContentId;
		String topContentTitle;
		String reason;

		Standing toStanding(int rank, boolean reigning) {
			return new Standing(rank, actor, score, likes, comments, views, followers, supporters,
					topContentType, topContentId, topContentTitle, reason, reigning);
		}
	}
}
