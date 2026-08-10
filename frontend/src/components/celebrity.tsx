"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { reportError } from "@/lib/errors";
import { compact, timeAgo } from "@/lib/format";
import type { CelebrityBadge, CelebrityBoard } from "@/lib/types";
import { Avatar } from "./ui";

/**
 * The crown that follows the score around the app.
 *
 * <p>Rank 1 without the crown is possible and is shown differently on purpose:
 * leading the board is not the same as holding the title, because a challenger
 * has to clear the incumbent by a clear margin before the crown moves. Showing
 * both states is what makes that rule visible instead of confusing.
 */
export function CelebrityMark({
  badge,
  size = "small",
}: {
  badge: CelebrityBadge | null | undefined;
  size?: "small" | "large";
}) {
  if (!badge || (!badge.reigning && badge.rank == null)) return null;
  if (badge.reigning) {
    return (
      <span className="celeb-mark" data-size={size} title={badge.reason ?? "Platform celebrity"}>
        <span className="crown">♛</span> Celebrity of AnvoraX
      </span>
    );
  }
  return (
    <span className="celeb-mark" data-tone="rank" data-size={size} title={badge.reason ?? undefined}>
      #{badge.rank} today
    </span>
  );
}

/**
 * The trending spotlight.
 *
 * <p>`compact` picks the sidebar form: same data, one column, no leaderboard.
 * Both fetch the whole board rather than just `/current` because the runner-up
 * gap is the most interesting number on the card — "leading by 40" says more
 * than any raw score does.
 */
export function CelebritySpotlight({ compactMode = false }: { compactMode?: boolean }) {
  const [board, setBoard] = useState<CelebrityBoard | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let live = true;
    const load = () =>
      api
        .celebrityBoard()
        .then((next) => live && setBoard(next))
        .catch((cause) => {
          reportError("celebrity board", cause);
          if (live) setFailed(true);
        });
    void load();
    // The crown can change between two refreshes of a page nobody reloaded, so
    // the spotlight polls on the same cadence the server rescores at.
    const timer = window.setInterval(load, 120_000);
    return () => {
      live = false;
      window.clearInterval(timer);
    };
  }, []);

  if (failed) return null;

  const star = board?.celebrity ?? null;

  if (!star) {
    if (compactMode) return null;
    return (
      <section className="panel celeb-panel" data-empty="true">
        <div className="section-header">
          <div>
            <h2>
              <span className="crown">♛</span> Celebrity of AnvoraX
            </h2>
            <p>
              The crown is vacant. Whoever earns the most likes, comments and follows in the next{" "}
              {board?.windowHours ?? 24} hours takes it.
            </p>
          </div>
        </div>
      </section>
    );
  }

  const held = star.heldForMinutes;
  const heldLabel = held < 60 ? `${Math.max(1, held)}m` : `${Math.floor(held / 60)}h ${held % 60}m`;

  if (compactMode) {
    return (
      <div className="celeb-mini">
        <div className="celeb-mini-head">
          <span className="crown">♛</span> Celebrity of AnvoraX
        </div>
        <Link className="celeb-mini-body" href={`/profile/${star.actor.handle}`}>
          <span className="celeb-avatar" data-size="mini">
            <Avatar name={star.actor.handle} url={star.actor.avatarUrl} size={46} />
          </span>
          <span className="celeb-mini-text">
            <strong>{star.actor.displayName || star.actor.handle}</strong>
            <span className="muted">@{star.actor.handle}</span>
            <span className="celeb-reason">{star.reason}</span>
          </span>
        </Link>
        <div className="celeb-mini-score">
          <span>{compact(Math.round(star.score))} pts</span>
          <span>held {heldLabel}</span>
        </div>
      </div>
    );
  }

  return (
    <section className="panel celeb-panel">
      <div className="celeb-hero">
        <div className="celeb-hero-main">
          <Link href={`/profile/${star.actor.handle}`} className="celeb-avatar" data-size="hero">
            <Avatar name={star.actor.handle} url={star.actor.avatarUrl} size={96} />
            <span className="celeb-crown-badge">♛</span>
          </Link>

          <div className="celeb-hero-text">
            <span className="celeb-mark" data-size="large">
              <span className="crown">♛</span> Celebrity of AnvoraX
            </span>
            <h2>
              <Link href={`/profile/${star.actor.handle}`}>{star.actor.displayName || star.actor.handle}</Link>
            </h2>
            <p className="muted">@{star.actor.handle}</p>
            <p className="celeb-reason">{star.reason}</p>
            {star.highlight ? <p className="celeb-highlight">{star.highlight}</p> : null}
            <div className="celeb-facts">
              <span>♥ {compact(star.likes)} likes</span>
              <span>✎ {compact(star.comments)} comments</span>
              <span>◔ {compact(star.views)} views</span>
              <span>＋ {compact(star.followers)} follows</span>
              <span>◍ {compact(star.supporters)} people</span>
            </div>
          </div>
        </div>

        <div className="celeb-score">
          <strong>{compact(Math.round(star.score))}</strong>
          <span>score</span>
          <span className="celeb-lead">
            {star.runnerUpScore > 0
              ? `leading by ${compact(Math.max(0, Math.round(star.lead)))}`
              : "no challenger yet"}
          </span>
          <span className="muted">crowned {star.crownedAt ? timeAgo(star.crownedAt) : "just now"}</span>
          {star.previousHandle ? <span className="muted">took it from @{star.previousHandle}</span> : null}
        </div>
      </div>

      {board && board.standings.length > 1 ? (
        <div className="celeb-board">
          <div className="celeb-board-head">
            <strong>Chasing the crown</strong>
            <span className="muted">
              scored over {board.windowHours}h · a challenger needs a{" "}
              {Math.round((board.takeoverMargin - 1) * 100)}% lead to take over
            </span>
          </div>
          {board.standings.slice(0, 6).map((row) => (
            <Link key={row.actor.actorId} className="celeb-row" href={`/profile/${row.actor.handle}`}>
              <span className="celeb-rank" data-top={row.reigning}>
                {row.reigning ? "♛" : row.rank}
              </span>
              <Avatar name={row.actor.handle} url={row.actor.avatarUrl} size={32} />
              <span className="celeb-row-text">
                <strong>{row.actor.displayName || row.actor.handle}</strong>
                <span className="muted">{row.reason}</span>
              </span>
              <span className="celeb-row-score">{compact(Math.round(row.score))}</span>
            </Link>
          ))}
        </div>
      ) : null}
    </section>
  );
}
