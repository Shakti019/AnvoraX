"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { timeAgo } from "@/lib/format";
import { useSession } from "@/lib/session";
import type { StoryReel, StoryResponse } from "@/lib/types";
import { Avatar, Button } from "./ui";

export function StoryBar({ embedded = false }: { embedded?: boolean }) {
  const { me, mode } = useSession();
  const [reels, setReels] = useState<StoryReel[]>([]);
  const [mine, setMine] = useState<StoryResponse[]>([]);
  const [viewing, setViewing] = useState<{ reel: StoryReel; index: number } | null>(null);
  const [composing, setComposing] = useState(false);
  const [caption, setCaption] = useState("");
  const [busy, setBusy] = useState(false);

  const load = () => {
    api.storyReels().then(setReels).catch(() => setReels([]));
    api.myStories().then(setMine).catch(() => setMine([]));
  };

  useEffect(load, []);

  // Opening a frame marks it seen, which is what flips the ring to grey and
  // feeds the author's viewer list.
  useEffect(() => {
    if (!viewing) return;
    const frame = viewing.reel.stories[viewing.index];
    if (frame && !frame.own) {
      api.markStorySeen(frame.id).catch(() => undefined);
    }
  }, [viewing]);

  const post = async () => {
    if (!caption.trim() || busy) return;
    setBusy(true);
    try {
      await api.createStory({ caption: caption.trim(), visibility: "PUBLIC" });
      setCaption("");
      setComposing(false);
      load();
    } finally {
      setBusy(false);
    }
  };

  const current = viewing?.reel.stories[viewing.index];

  const content = (
    <>
      <div className="story-bar">
        <button type="button" className="story-ring" data-self="true" onClick={() => setComposing((open) => !open)}>
          <div className="ring">
            <Avatar name={me?.handle} url={me?.avatarUrl} anonymous={mode === "ANONYMOUS"} size={59} />
          </div>
          <span>{mine.length > 0 ? "Your story" : "Add story"}</span>
        </button>

        {reels.map((reel) => (
          <button
            key={reel.author?.actorId ?? Math.random()}
            type="button"
            className="story-ring"
            data-seen={reel.allSeen}
            onClick={() => setViewing({ reel, index: 0 })}
          >
            <div className="ring">
              <Avatar
                name={reel.author?.handle}
                url={reel.author?.avatarUrl}
                anonymous={reel.author?.anonymous}
                size={59}
              />
            </div>
            <span>{reel.author?.handle}</span>
          </button>
        ))}

        {reels.length === 0 ? (
          <div className="muted" style={{ alignSelf: "center", fontSize: "0.85rem" }}>
            No live stories from people you follow.
          </div>
        ) : null}
      </div>

      {composing ? (
        <div className="inline" style={{ flexWrap: "nowrap", marginTop: 10 }}>
          <input
            className="field"
            placeholder="Say something — expires in 24 hours"
            value={caption}
            onChange={(event) => setCaption(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") void post();
            }}
          />
          <Button small onClick={() => void post()} disabled={busy || !caption.trim()}>
            Share
          </Button>
          {/* A photo or clip story needs the editor, so hand that case to the studio. */}
          <Link href="/create" className="button ghost small" style={{ whiteSpace: "nowrap" }}>
            ◧ Photo
          </Link>
        </div>
      ) : null}

      {viewing && current ? (
        <div className="overlay-root" role="presentation" onClick={() => setViewing(null)}>
          <div className="overlay-card" role="presentation" onClick={(event) => event.stopPropagation()}>
            <div className="inline">
              <Avatar
                name={current.author?.handle}
                url={current.author?.avatarUrl}
                anonymous={current.author?.anonymous}
                size={34}
              />
              <strong>{current.author?.displayName}</strong>
              <span className="muted" style={{ margin: 0, fontSize: "0.8rem" }}>
                {timeAgo(current.createdAt)}
              </span>
              <span className="muted" style={{ marginLeft: "auto", fontSize: "0.8rem" }}>
                {viewing.index + 1}/{viewing.reel.stories.length}
              </span>
            </div>

            <div
              className="story-canvas"
              style={current.backgroundColor ? { background: current.backgroundColor } : undefined}
            >
              {current.media?.url ? (
                current.media.kind === "VIDEO" ? (
                  <video src={current.media.url} controls autoPlay style={{ width: "100%", borderRadius: 12 }} />
                ) : (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={current.media.url} alt="" style={{ width: "100%", borderRadius: 12 }} />
                )
              ) : (
                <p>{current.caption}</p>
              )}
            </div>

            <div className="row">
              <Button
                variant="ghost"
                small
                disabled={viewing.index === 0}
                onClick={() => setViewing({ ...viewing, index: viewing.index - 1 })}
              >
                ‹ Prev
              </Button>
              <span className="muted" style={{ fontSize: "0.8rem" }}>
                ◔ {current.viewCount}
              </span>
              <Button
                variant="ghost"
                small
                disabled={viewing.index >= viewing.reel.stories.length - 1}
                onClick={() => setViewing({ ...viewing, index: viewing.index + 1 })}
              >
                Next ›
              </Button>
            </div>
          </div>
        </div>
      ) : null}
    </>
  );

  return embedded ? <div className="story-shell">{content}</div> : <section className="panel">{content}</section>;
}
