package com.anvorax.celebrity.dto;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.model.ContentType;

import java.time.Instant;
import java.util.List;

/**
 * The public shapes of the celebrity system. Grouped in one file because they
 * are only ever used together and reading them side by side is how the ranking
 * makes sense.
 */
public final class CelebrityDtos {

	private CelebrityDtos() {
	}

	/**
	 * One creator's position on the 24-hour board.
	 *
	 * @param reason a rendered sentence — the spotlight shows the platform's
	 *               working, not a bare number, because "why is this person here"
	 *               is the first thing anyone asks
	 */
	public record Standing(
			int rank,
			AuthorView actor,
			double score,
			long likes,
			long comments,
			long views,
			long followers,
			long supporters,
			ContentType topContentType,
			String topContentId,
			String topContentTitle,
			String reason,
			boolean reigning) {
	}

	/** The reigning celebrity, or {@code null} when the crown is vacant. */
	public record Celebrity(
			AuthorView actor,
			double score,
			double runnerUpScore,
			double peakScore,
			double lead,
			long likes,
			long comments,
			long views,
			long followers,
			long supporters,
			ContentType topContentType,
			String topContentId,
			String topContentTitle,
			String reason,
			String highlight,
			Instant crownedAt,
			long heldForMinutes,
			String previousHandle) {
	}

	/** Everything the trending spotlight needs in one request. */
	public record Board(
			Celebrity celebrity,
			List<Standing> standings,
			List<Handover> recentHandovers,
			Instant computedAt,
			int windowHours,
			double minScore,
			double takeoverMargin) {
	}

	/** A past crowning, for the "the crown has moved 4 times today" strip. */
	public record Handover(String handle, String displayName, String avatarUrl, double score, String reason,
			Instant startedAt, Instant endedAt, boolean reigning) {
	}

	/**
	 * Compact form attached to a profile so the page can restyle itself.
	 *
	 * @param rank {@code null} when the creator is not on the board at all
	 */
	public record Badge(boolean reigning, Integer rank, double score, String reason, Instant since) {

		public static final Badge NONE = new Badge(false, null, 0, null, null);
	}
}
