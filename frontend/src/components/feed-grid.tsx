"use client";

import Link from "next/link";
import { useEffect } from "react";
import { api } from "@/lib/api";
import { reportError } from "@/lib/errors";
import { compact, duration, timeAgo } from "@/lib/format";
import type { PostResponse, ShortResponse, VideoResponse } from "@/lib/types";
import { DeleteButton } from "./owner-actions";
import { PostCard } from "./post-card";
import { AuthorChip, Button } from "./ui";

/** Matches the composite key used by {@link FeedEntry}, so a parent can drop the row. */
export type RemoveHandler = (entryId: string) => void;

/**
 * One feed, three content shapes.
 *
 * <p>Videos, shorts and posts used to live on three routes, which meant a
 * visitor had to already know which one held the thing they wanted. They are
 * one grid now. The tile keeps each shape's own language — a 16:9 thumbnail
 * with a duration stamp reads as a video, a 9:16 tile reads as a short, a
 * square crop reads as a photo — because collapsing them into one identical
 * card is what would actually make the feed unreadable.
 */
export type FeedEntry =
  | { kind: "post"; id: string; at: number; post: PostResponse }
  | { kind: "video"; id: string; at: number; video: VideoResponse }
  | { kind: "short"; id: string; at: number; short: ShortResponse };

const stamp = (iso: string | null) => (iso ? Date.parse(iso) : 0);

export const asPost = (post: PostResponse): FeedEntry => ({
  kind: "post",
  id: `post:${post.id}`,
  at: stamp(post.createdAt),
  post,
});
export const asVideo = (video: VideoResponse): FeedEntry => ({
  kind: "video",
  id: `video:${video.id}`,
  at: stamp(video.createdAt),
  video,
});
export const asShort = (short: ShortResponse): FeedEntry => ({
  kind: "short",
  id: `short:${short.id}`,
  at: stamp(short.createdAt),
  short,
});

/** The first renderable image or clip on a post, if it has one. */
function cover(post: PostResponse) {
  return post.media.find((item) => item.url && (item.kind === "IMAGE" || item.kind === "VIDEO")) ?? null;
}

function VideoTile({
  video,
  onOpen,
  onRemoved,
}: {
  video: VideoResponse;
  onOpen: () => void;
  onRemoved?: RemoveHandler;
}) {
  return (
    <article className="tile" data-kind="video">
      <button type="button" className="tile-media" data-ratio="wide" onClick={onOpen}>
        {video.thumbnailUrl ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={video.thumbnailUrl} alt="" loading="lazy" />
        ) : (
          <span className="tile-fallback">▶</span>
        )}
        {video.duration ? <span className="stamp">{duration(video.duration)}</span> : null}
        {video.resumeAt && video.duration ? (
          <span className="progress" style={{ width: `${Math.min(100, (video.resumeAt / video.duration) * 100)}%` }} />
        ) : null}
      </button>
      {video.own ? (
        <span className="tile-owner">
          <DeleteButton kind="video" id={video.id} compact onDeleted={() => onRemoved?.(`video:${video.id}`)} />
        </span>
      ) : null}
      <div className="tile-foot">
        <AuthorChip author={video.author} size={34} />
        <div className="tile-meta">
          <h3 onClick={onOpen}>{video.title}</h3>
          <span className="sub">{video.author?.displayName ?? `@${video.author?.handle}`}</span>
          <span className="sub">
            {compact(video.viewCount)} views · {timeAgo(video.createdAt)}
          </span>
        </div>
      </div>
    </article>
  );
}

function ShortTile({ short, onRemoved }: { short: ShortResponse; onRemoved?: RemoveHandler }) {
  return (
    <article className="tile" data-kind="short">
      <Link className="tile-media" data-ratio="tall" href="/shorts">
        {short.thumbnailUrl ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={short.thumbnailUrl} alt="" loading="lazy" />
        ) : (
          <span className="tile-fallback">⚡</span>
        )}
        <span className="kind-flag">⚡ Short</span>
        <span className="tile-overlay">
          <strong>{short.caption ?? "Untitled"}</strong>
          <span>
            @{short.author?.handle} · {compact(short.viewCount)} views
          </span>
        </span>
      </Link>
      {short.own ? (
        <span className="tile-owner">
          <DeleteButton kind="short" id={short.id} compact onDeleted={() => onRemoved?.(`short:${short.id}`)} />
        </span>
      ) : null}
    </article>
  );
}

function PostTile({ post, onOpen, onRemoved }: { post: PostResponse; onOpen: () => void; onRemoved?: RemoveHandler }) {
  const image = cover(post);
  const gallery = post.media.filter((item) => item.url).length > 1;
  const owner = post.own ? (
    <span className="tile-owner">
      <DeleteButton kind="post" id={post.id} compact onDeleted={() => onRemoved?.(`post:${post.id}`)} />
    </span>
  ) : null;

  if (!image) {
    // A text post has no crop to show, so the text itself is the tile. Without
    // this it would render as an empty grey square next to real photos.
    return (
      <article className="tile" data-kind="text">
        <button type="button" className="tile-text" onClick={onOpen}>
          {post.title ? <strong>{post.title}</strong> : null}
          <p>{post.text}</p>
        </button>
        {owner}
        <div className="tile-foot">
          <AuthorChip author={post.author} size={30} />
          <div className="tile-meta">
            <span className="sub strong">{post.author?.displayName ?? `@${post.author?.handle}`}</span>
            <span className="sub">
              ♥ {compact(post.likeCount)} · ✎ {compact(post.commentCount)} · {timeAgo(post.createdAt)}
            </span>
          </div>
        </div>
      </article>
    );
  }

  return (
    <article className="tile" data-kind="photo">
      <button type="button" className="tile-media" data-ratio="square" onClick={onOpen}>
        {image.kind === "VIDEO" ? (
          <>
            <video src={image.url ?? ""} muted preload="metadata" />
            <span className="kind-flag">▶ Clip</span>
          </>
        ) : (
          <>
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src={image.url ?? ""} alt="" loading="lazy" />
            {gallery ? <span className="kind-flag">❏ {post.media.length}</span> : null}
          </>
        )}
        <span className="tile-hover">
          ♥ {compact(post.likeCount)} &nbsp; ✎ {compact(post.commentCount)}
        </span>
      </button>
      {owner}
      <div className="tile-foot">
        <AuthorChip author={post.author} size={30} />
        <div className="tile-meta">
          <span className="sub strong">{post.author?.displayName ?? `@${post.author?.handle}`}</span>
          <span className="sub">{post.title ?? post.text ?? timeAgo(post.createdAt)}</span>
        </div>
      </div>
    </article>
  );
}

export function FeedGrid({
  items,
  onOpen,
  onRemoved,
}: {
  items: FeedEntry[];
  onOpen: (item: FeedEntry) => void;
  /** Drop the entry with this composite id from your list. Fired after the server confirms. */
  onRemoved?: RemoveHandler;
}) {
  return (
    <div className="feed-grid">
      {items.map((item) =>
        item.kind === "video" ? (
          <VideoTile key={item.id} video={item.video} onOpen={() => onOpen(item)} onRemoved={onRemoved} />
        ) : item.kind === "short" ? (
          <ShortTile key={item.id} short={item.short} onRemoved={onRemoved} />
        ) : (
          <PostTile key={item.id} post={item.post} onOpen={() => onOpen(item)} onRemoved={onRemoved} />
        ),
      )}
    </div>
  );
}

/**
 * The Instagram-style overlay. A post opens in place rather than on its own
 * route because losing the feed's scroll position to read one caption is the
 * single most annoying thing a grid can do.
 */
export function FeedLightbox({
  item,
  onClose,
  recommendations = [],
  onSelect,
  onRemoved,
}: {
  item: FeedEntry;
  onClose: () => void;
  recommendations?: FeedEntry[];
  onSelect?: (item: FeedEntry) => void;
  onRemoved?: RemoveHandler;
}) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    document.body.style.overflow = "hidden";
    return () => {
      window.removeEventListener("keydown", onKey);
      document.body.style.overflow = "";
    };
  }, [onClose]);

  useEffect(() => {
    if (item.kind === "video")
      api.recordVideoView(item.video.id).catch((cause) => reportError("record video view", cause));
  }, [item]);

  const nextItems = recommendations.filter((entry) => entry.id !== item.id).slice(0, 8);

  // Deleting the thing you are looking at has to close the thing you are
  // looking at — otherwise the overlay sits there showing a post the server no
  // longer has, which is exactly what "delete doesn't work" looked like.
  const dropped = (entryId: string) => {
    onRemoved?.(entryId);
    onClose();
  };

  return (
    <div className="lightbox" onClick={onClose} role="dialog" aria-modal="true">
      <div className="lightbox-inner" onClick={(event) => event.stopPropagation()}>
        <button type="button" className="lightbox-close" onClick={onClose} aria-label="Close">
          ✕
        </button>

        <div className="lightbox-shell">
          <div className="lightbox-main">
            {item.kind === "video" ? (
              <div className="panel" style={{ display: "grid", gap: 12 }}>
                <video
                  src={item.video.videoUrl ?? ""}
                  controls
                  autoPlay
                  className="player"
                  onTimeUpdate={(event) => {
                    const seconds = Math.floor(event.currentTarget.currentTime);
                    // A resume point every ten seconds, not every frame.
                    if (seconds > 0 && seconds % 10 === 0) {
                      api
                        .saveProgress(item.video.id, seconds)
                        .catch((cause) => reportError("save playback progress", cause));
                    }
                  }}
                />
                <h2>{item.video.title}</h2>
                <div className="row">
                  <Link href={`/profile/${item.video.author?.handle ?? ""}`} className="inline" style={{ gap: 10 }}>
                    <AuthorChip author={item.video.author} size={38} />
                    <span>
                      <strong>{item.video.author?.displayName ?? `@${item.video.author?.handle}`}</strong>
                      <span className="muted" style={{ display: "block", fontSize: "0.8rem" }}>
                        {compact(item.video.viewCount)} views · {timeAgo(item.video.createdAt)}
                      </span>
                    </span>
                  </Link>
                  <Button
                    variant={item.video.liked ? "primary" : "ghost"}
                    small
                    onClick={() =>
                      void api.like("VIDEO", item.video.id).catch((cause) => reportError("video like", cause))
                    }
                  >
                    ♥ {compact(item.video.likeCount)}
                  </Button>
                  {item.video.own ? (
                    <DeleteButton kind="video" id={item.video.id} onDeleted={() => dropped(item.id)} />
                  ) : null}
                </div>
                {item.video.description ? <p className="muted">{item.video.description}</p> : null}
              </div>
            ) : item.kind === "post" ? (
              <PostCard post={item.post} onRemoved={() => dropped(item.id)} />
            ) : null}
          </div>

          {nextItems.length > 0 ? (
            <div className="recommendation-bar" aria-label="Watch next">
              <div className="recommendation-head">
                <span className="rail-kicker">Up next</span>
                <h3>More to watch</h3>
              </div>
              <div className="recommendation-list">
                {nextItems.slice(0, 4).map((entry) =>
                  entry.kind === "video" ? (
                    <button key={entry.id} type="button" className="recommendation-card" onClick={() => onSelect?.(entry)}>
                      <div className="recommendation-thumb">
                        {entry.video.thumbnailUrl ? (
                          // eslint-disable-next-line @next/next/no-img-element
                          <img src={entry.video.thumbnailUrl} alt="" loading="lazy" />
                        ) : (
                          <span>▶</span>
                        )}
                      </div>
                      <div className="recommendation-copy">
                        <strong>{entry.video.title}</strong>
                        <span>@{entry.video.author?.handle ?? "user"}</span>
                      </div>
                    </button>
                  ) : entry.kind === "short" ? (
                    <button key={entry.id} type="button" className="recommendation-card" onClick={() => onSelect?.(entry)}>
                      <div className="recommendation-thumb tall">
                        {entry.short.thumbnailUrl ? (
                          // eslint-disable-next-line @next/next/no-img-element
                          <img src={entry.short.thumbnailUrl} alt="" loading="lazy" />
                        ) : (
                          <span>⚡</span>
                        )}
                      </div>
                      <div className="recommendation-copy">
                        <strong>{entry.short.caption ?? "Short"}</strong>
                        <span>@{entry.short.author?.handle ?? "user"}</span>
                      </div>
                    </button>
                  ) : (
                    <button key={entry.id} type="button" className="recommendation-card" onClick={() => onSelect?.(entry)}>
                      <div className="recommendation-thumb square">
                        {entry.post.media.find((item) => item.url) ? (
                          <span>✎</span>
                        ) : (
                          <span>◦</span>
                        )}
                      </div>
                      <div className="recommendation-copy">
                        <strong>{entry.post.title ?? entry.post.text?.slice(0, 54) ?? "Post"}</strong>
                        <span>@{entry.post.author?.handle ?? "user"}</span>
                      </div>
                    </button>
                  ),
                )}
              </div>
            </div>
          ) : null}
        </div>
      </div>
    </div>
  );
}
