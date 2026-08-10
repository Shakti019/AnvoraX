"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { DeleteButton } from "@/components/owner-actions";
import { Shell } from "@/components/shell";
import { Alert, AuthorChip, Button, Empty, Loading, Tabs } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { compact } from "@/lib/format";
import type { ShortResponse } from "@/lib/types";

type Surface = "feed" | "trending" | "following";

export default function ShortsPage() {
  const [surface, setSurface] = useState<Surface>("feed");
  const [clips, setClips] = useState<ShortResponse[]>([]);
  const [index, setIndex] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const videoRef = useRef<HTMLVideoElement>(null);

  const load = useCallback(async (which: Surface) => {
    setLoading(true);
    setError(null);
    setIndex(0);
    try {
      const result =
        which === "trending"
          ? await api.shortsTrending()
          : which === "following"
            ? await api.shortsFollowing()
            : await api.shortsFeed();
      setClips(result.content);
    } catch (cause) {
      reportError(`shorts ${which}`, cause);
      setClips([]);
      setError(messageOf(cause, "Could not load shorts."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load(surface);
  }, [surface, load]);

  const current = clips[index];

  // A view is only recorded once per clip per mount; the backend also collapses
  // repeats, but sending one request is what keeps the ranking signal honest.
  useEffect(() => {
    if (!current) return;
    api.recordShortView(current.id, false, 0).catch((cause) => reportError("record short view", cause));
  }, [current?.id]);

  const advance = (delta: number) => {
    const next = index + delta;
    if (next < 0 || next >= clips.length) return;
    const clip = clips[index];
    const element = videoRef.current;
    // Report completion when the viewer watched most of it — the strongest
    // positive signal the ranking formula has.
    if (clip && element && element.duration > 0 && element.currentTime / element.duration > 0.8) {
      api
        .recordShortView(clip.id, true, Math.floor(element.currentTime))
        .catch((cause) => reportError("record short completion", cause));
    }
    setIndex(next);
  };

  const react = async (kind: "like" | "bookmark" | "share") => {
    if (!current) return;
    const updated = [...clips];
    if (kind === "like") {
      const liked = !current.liked;
      updated[index] = { ...current, liked, likeCount: current.likeCount + (liked ? 1 : -1) };
      setClips(updated);
      await (liked ? api.like("SHORT", current.id) : api.clearReaction("SHORT", current.id)).catch((cause) => {
        reportError("short reaction", cause);
        setClips(clips);
        setError(messageOf(cause, "That reaction did not stick."));
      });
    } else if (kind === "bookmark") {
      const bookmarked = !current.bookmarked;
      updated[index] = { ...current, bookmarked };
      setClips(updated);
      await (bookmarked ? api.bookmark("SHORT", current.id) : api.removeBookmark("SHORT", current.id)).catch(
        (cause) => {
          reportError("short bookmark", cause);
          setClips(clips);
          setError(messageOf(cause, "That bookmark did not save."));
        },
      );
    } else {
      updated[index] = { ...current, shareCount: current.shareCount + 1 };
      setClips(updated);
      await api.shareShort(current.id).catch((cause) => {
        reportError("share short", cause);
        setClips(clips);
        setError(messageOf(cause, "Could not share that clip."));
      });
    }
  };

  return (
    <Shell width="narrow" title="Shorts" subtitle="An endless ranked feed — completion, shares and velocity decide the order.">
      <Tabs
        value={surface}
        options={[
          ["feed", "For you"],
          ["trending", "Trending"],
          ["following", "Following"],
        ]}
        onChange={setSurface}
      />

      {error ? <Alert>{error}</Alert> : null}
      {loading ? <Loading rows={2} /> : null}

      {!loading && !current ? (
        <div className="panel">
          <Empty glyph="⚡" title="No shorts yet" hint="Once clips are uploaded they queue up here." />
        </div>
      ) : null}

      {current ? (
        <section className="panel shorts-stage">
          {/* A 9:16 player has to be bounded by viewport *height*, not width, or
              it grows taller than the screen and the controls fall off. */}
          <div className="shorts-frame">
            <video
              ref={videoRef}
              key={current.id}
              src={current.videoUrl ?? ""}
              poster={current.thumbnailUrl ?? undefined}
              controls
              autoPlay
              loop
              playsInline
              className="player shorts-player"
            />
            {current.own ? (
              <span className="tile-owner">
                <DeleteButton
                  kind="short"
                  id={current.id}
                  compact
                  onDeleted={(id) => {
                    setClips((existing) => existing.filter((clip) => clip.id !== id));
                    setIndex((position) => Math.max(0, Math.min(position, clips.length - 2)));
                  }}
                />
              </span>
            ) : null}
          </div>

          <div className="inline" style={{ justifyContent: "center" }}>
            <AuthorChip author={current.author} size={36} />
            <div>
              <strong>@{current.author?.handle}</strong>
              <div className="muted" style={{ fontSize: "0.8rem" }}>
                {current.soundName ?? "Original sound"}
              </div>
            </div>
          </div>

          {current.caption ? <p style={{ textAlign: "center", maxWidth: 480 }}>{current.caption}</p> : null}

          {current.hashtags.length > 0 ? (
            <div className="chip-row" style={{ justifyContent: "center" }}>
              {current.hashtags.map((tag) => (
                <span key={tag} className="chip">
                  #{tag}
                </span>
              ))}
            </div>
          ) : null}

          <div className="inline" style={{ justifyContent: "center" }}>
            <Button variant={current.liked ? "primary" : "ghost"} small onClick={() => void react("like")}>
              ♥ {compact(current.likeCount)}
            </Button>
            <Button variant="ghost" small>
              ✎ {compact(current.commentCount)}
            </Button>
            <Button variant={current.bookmarked ? "primary" : "ghost"} small onClick={() => void react("bookmark")}>
              ❏ {compact(current.bookmarkCount)}
            </Button>
            <Button variant="ghost" small onClick={() => void react("share")}>
              ↗ {compact(current.shareCount)}
            </Button>
            {current.remixCount > 0 ? <span className="chip">{compact(current.remixCount)} remixes</span> : null}
          </div>

          <div className="inline">
            <Button variant="secondary" small disabled={index === 0} onClick={() => advance(-1)}>
              ‹ Previous
            </Button>
            <span className="muted" style={{ fontSize: "0.8rem" }}>
              {index + 1} / {clips.length}
            </span>
            <Button variant="secondary" small disabled={index >= clips.length - 1} onClick={() => advance(1)}>
              Next ›
            </Button>
          </div>
        </section>
      ) : null}
    </Shell>
  );
}
