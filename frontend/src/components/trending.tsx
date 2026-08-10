"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import type { SearchHit } from "@/lib/types";

/**
 * Trending, rewritten.
 *
 * <p>The old version printed the raw ranker output — `post · score 40.0` — which
 * tells a reader nothing: the number has no unit, no ceiling, and no meaning
 * next to the row above it. What a person actually wants from a trending list is
 * the ranking, what kind of thing it is, and roughly how far ahead of the next
 * one it is. So the score becomes a bar measured against the leader, the type
 * becomes an icon, and the number never appears.
 */
const GLYPH: Record<string, string> = {
  POST: "✎",
  VIDEO: "▶",
  SHORT: "⚡",
  STORY: "◍",
  USER: "◉",
  COMMUNITY: "◈",
};

const LABEL: Record<string, string> = {
  POST: "Post",
  VIDEO: "Video",
  SHORT: "Short",
  STORY: "Story",
  USER: "Creator",
  COMMUNITY: "Community",
};

function hrefFor(hit: SearchHit): string {
  if (hit.type === "VIDEO" || hit.type === "SHORT") return hit.type === "SHORT" ? "/shorts" : "/home";
  if (hit.type === "USER" && hit.authorHandle) return `/profile/${hit.authorHandle}`;
  return `/search?q=${encodeURIComponent(hit.title)}`;
}

export function Trending({ variant = "rail", limit = 8 }: { variant?: "rail" | "board"; limit?: number }) {
  const [hits, setHits] = useState<SearchHit[]>([]);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    let live = true;
    const load = () =>
      api
        .trending()
        .then((result) => live && setHits(result.trending.slice(0, limit)))
        .catch((cause) => reportError("trending", cause))
        .finally(() => live && setLoaded(true));
    void load();
    // Trending is a live ranking; a tab left open for an hour should not still
    // be showing the ordering from when it was opened.
    const timer = window.setInterval(load, 90_000);
    return () => {
      live = false;
      window.clearInterval(timer);
    };
  }, [limit]);

  if (loaded && hits.length === 0) return null;

  // Every bar is drawn relative to the leader rather than to an absolute
  // maximum, so the widths stay meaningful whatever scale the ranker is on.
  const peak = Math.max(1, ...hits.map((hit) => hit.score));

  return (
    <section className={variant === "board" ? "panel trend-panel" : "trend-rail"}>
      <div className="trend-head">
        <h3>
          <i className="live-dot" /> Trending now
        </h3>
        <span className="muted">across posts, videos and shorts</span>
      </div>

      <ol className="trend-list" data-variant={variant}>
        {hits.map((hit, index) => (
          <li key={`${hit.type}-${hit.id}`}>
            <Link className="trend-row" href={hrefFor(hit)}>
              <span className="trend-rank" data-lead={index === 0}>
                {index + 1}
              </span>
              <span className="trend-body">
                <span className="trend-kind">
                  <i>{GLYPH[hit.type] ?? "✦"}</i>
                  {LABEL[hit.type] ?? hit.type.toLowerCase()}
                  {hit.authorHandle ? <em>@{hit.authorHandle}</em> : null}
                  {hit.createdAt ? <em>{timeAgo(hit.createdAt)}</em> : null}
                </span>
                <strong className="trend-title">{hit.title}</strong>
                {hit.snippet && variant === "board" ? <span className="trend-snip">{hit.snippet}</span> : null}
                <span className="trend-bar">
                  <i style={{ width: `${Math.max(8, Math.round((hit.score / peak) * 100))}%` }} />
                </span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  );
}
