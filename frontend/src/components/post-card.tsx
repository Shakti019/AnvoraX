"use client";

import Link from "next/link";
import { useState } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { compact, timeAgo } from "@/lib/format";
import type { CommentResponse, MediaItem, PostResponse } from "@/lib/types";
import { DeleteButton } from "./owner-actions";
import { Alert, AuthorChip, Button } from "./ui";

/** Renders #hashtags and @mentions as links without dangerouslySetInnerHTML. */
function RichText({ text }: { text: string }) {
  const parts = text.split(/(\s+)/);
  return (
    <>
      {parts.map((part, index) => {
        if (/^#[\w-]+$/.test(part)) {
          return (
            <Link key={index} className="tag" href={`/hashtag/${part.slice(1)}`}>
              {part}
            </Link>
          );
        }
        if (/^@[\w.]+$/.test(part)) {
          return (
            <Link key={index} className="tag" href={`/profile/${part.slice(1)}`}>
              {part}
            </Link>
          );
        }
        return <span key={index}>{part}</span>;
      })}
    </>
  );
}

/**
 * One item renders full-bleed; several become a swipeable carousel with an
 * Instagram-style counter, which keeps a ten-photo post from turning the feed
 * into a wall of thumbnails.
 */
function PostMedia({ media }: { media: MediaItem[] }) {
  const [index, setIndex] = useState(0);

  const render = (item: MediaItem) =>
    item.kind === "VIDEO" ? (
      <video key={item.key} src={item.url ?? ""} controls preload="metadata" playsInline />
    ) : item.kind === "AUDIO" ? (
      <audio key={item.key} src={item.url ?? ""} controls style={{ width: "100%", padding: 16 }} />
    ) : (
      // eslint-disable-next-line @next/next/no-img-element
      <img key={item.key} src={item.url ?? ""} alt="" loading="lazy" />
    );

  if (media.length === 1) {
    return <div className="post-media">{render(media[0])}</div>;
  }

  return (
    <div className="carousel">
      <div
        className="slides"
        onScroll={(event) => {
          const el = event.currentTarget;
          setIndex(Math.round(el.scrollLeft / Math.max(1, el.clientWidth)));
        }}
      >
        {media.map(render)}
      </div>
      <span className="counter">
        {Math.min(index + 1, media.length)}/{media.length}
      </span>
      <div className="dots">
        {media.map((item, position) => (
          <i key={item.key} data-on={position === index} />
        ))}
      </div>
    </div>
  );
}

export function PostCard({ post, onRemoved }: { post: PostResponse; onRemoved?: (id: string) => void }) {
  const [state, setState] = useState(post);
  const [comments, setComments] = useState<CommentResponse[] | null>(null);
  const [commentText, setCommentText] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // The counters move before the request resolves; a failure rolls the whole
  // card back, so a dropped request can never leave a wrong count on screen.
  const toggleLike = async () => {
    const previous = state;
    const liked = !state.liked;
    setState({
      ...state,
      liked,
      disliked: liked ? false : state.disliked,
      likeCount: state.likeCount + (liked ? 1 : -1),
      dislikeCount: state.dislikeCount - (liked && state.disliked ? 1 : 0),
    });
    try {
      if (liked) await api.like("POST", state.id);
      else await api.clearReaction("POST", state.id);
    } catch (cause) {
      reportError("post reaction", cause);
      setState(previous);
      setError(messageOf(cause, "That reaction did not stick."));
    }
  };

  const toggleBookmark = async () => {
    const previous = state;
    const bookmarked = !state.bookmarked;
    setState({ ...state, bookmarked, bookmarkCount: state.bookmarkCount + (bookmarked ? 1 : -1) });
    try {
      if (bookmarked) await api.bookmark("POST", state.id);
      else await api.removeBookmark("POST", state.id);
    } catch (cause) {
      reportError("post bookmark", cause);
      setState(previous);
      setError(messageOf(cause, "That bookmark did not save."));
    }
  };

  const loadComments = async () => {
    if (comments) {
      setComments(null);
      return;
    }
    try {
      const result = await api.comments("POST", state.id);
      setComments(result.content);
    } catch (cause) {
      // An empty thread would read as "nobody has commented", which is a claim
      // this request is in no position to make.
      reportError("post comments", cause);
      setError(messageOf(cause, "Could not load the comments."));
    }
  };

  const addComment = async () => {
    if (!commentText.trim() || busy) return;
    setBusy(true);
    try {
      const created = await api.addComment("POST", state.id, { text: commentText.trim() });
      setComments([created, ...(comments ?? [])]);
      setState({ ...state, commentCount: state.commentCount + 1 });
      setCommentText("");
    } catch (cause) {
      // A rejected reply used to vanish silently — the box emptied and nothing
      // appeared, which reads as the comment having been posted.
      reportError("add comment", cause);
      setError(messageOf(cause, "Could not post that reply."));
    } finally {
      setBusy(false);
    }
  };

  const author = state.author;
  // Media renders in the order it was uploaded rather than grouped by kind, so a
  // carousel the author arranged as photo→clip→photo stays in that order.
  const media = state.media.filter((item) => item.url);

  return (
    <article className="post">
      <header className="post-head">
        <AuthorChip author={author} />
        <div className="who" style={{ flex: 1 }}>
          <div className="name">
            {author?.anonymous ? (
              <span>{author.displayName}</span>
            ) : (
              <Link href={`/profile/${author?.handle ?? ""}`}>{author?.displayName ?? "Unknown"}</Link>
            )}
            {author?.anonymous ? (
              <span className="badge" data-tone="anon">
                anon
              </span>
            ) : null}
            {state.flagged ? (
              <span className="badge" data-tone="danger">
                flagged
              </span>
            ) : null}
          </div>
          <div className="meta">
            @{author?.handle} · {timeAgo(state.createdAt)}
            {state.edited ? " · edited" : ""}
            {state.visibility !== "PUBLIC" ? ` · ${state.visibility.toLowerCase()}` : ""}
          </div>
        </div>
        {state.own ? <DeleteButton kind="post" id={state.id} onDeleted={onRemoved} /> : null}
      </header>

      {state.title ? <div className="post-title">{state.title}</div> : null}

      {state.text ? (
        <div className="post-body">
          <RichText text={state.text} />
        </div>
      ) : null}

      {state.repostOf ? (
        <div className="quote">
          <div className="meta muted" style={{ fontSize: "0.8rem" }}>
            Reposted @{state.repostOf.author?.handle}
          </div>
          {state.repostOf.title ? <div className="post-title">{state.repostOf.title}</div> : null}
          <div className="post-body" style={{ marginTop: 6 }}>
            {state.repostOf.text}
          </div>
          {state.repostOf.media.length > 0 ? (
            <PostMedia media={state.repostOf.media.filter((item) => item.url)} />
          ) : null}
        </div>
      ) : null}

      {media.length > 0 ? <PostMedia media={media} /> : null}

      <footer className="post-actions">
        <button type="button" className="act" data-on={state.liked} onClick={() => void toggleLike()}>
          ♥ {compact(state.likeCount)}
        </button>
        <button type="button" className="act" onClick={() => void loadComments()}>
          ✎ {compact(state.commentCount)}
        </button>
        <button
          type="button"
          className="act"
          data-kind="bookmark"
          data-on={state.bookmarked}
          onClick={() => void toggleBookmark()}
        >
          ❏ {compact(state.bookmarkCount)}
        </button>
        <span className="act" style={{ marginLeft: "auto", cursor: "default" }}>
          ◔ {compact(state.viewCount)}
        </span>
      </footer>

      {error ? <Alert>{error}</Alert> : null}

      {comments ? (
        <div className="list" style={{ borderTop: "1px solid var(--border)", paddingTop: 12 }}>
          <div className="inline" style={{ flexWrap: "nowrap" }}>
            <input
              className="field"
              placeholder="Write a reply…"
              value={commentText}
              onChange={(event) => setCommentText(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter") void addComment();
              }}
            />
            <Button small onClick={() => void addComment()} disabled={busy || !commentText.trim()}>
              Reply
            </Button>
          </div>
          {comments.length === 0 ? (
            <p className="muted" style={{ fontSize: "0.85rem" }}>
              No comments yet.
            </p>
          ) : (
            comments.map((comment) => (
              <div key={comment.id} className="list-item">
                <div className="inline" style={{ gap: 8 }}>
                  <AuthorChip author={comment.author} size={26} />
                  <strong style={{ fontSize: "0.85rem" }}>{comment.author?.displayName}</strong>
                  <span className="muted" style={{ fontSize: "0.75rem", margin: 0 }}>
                    {timeAgo(comment.createdAt)}
                  </span>
                </div>
                <div style={{ marginTop: 6, fontSize: "0.9rem" }}>{comment.text}</div>
              </div>
            ))
          )}
        </div>
      ) : null}
    </article>
  );
}
