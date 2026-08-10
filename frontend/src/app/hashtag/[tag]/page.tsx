"use client";

import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { PostCard } from "@/components/post-card";
import { Shell } from "@/components/shell";
import { Alert, Button, Empty, Loading } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import type { PostResponse } from "@/lib/types";

export default function HashtagPage() {
  const params = useParams<{ tag: string }>();
  const tag = decodeURIComponent(String(params.tag ?? ""));
  const [posts, setPosts] = useState<PostResponse[]>([]);
  const [page, setPage] = useState(0);
  const [last, setLast] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    setError(null);
    api
      .postsByHashtag(tag, page)
      .then((result) => {
        setPosts((existing) => (page === 0 ? result.content : [...existing, ...result.content]));
        setLast(result.last);
      })
      .catch((cause) => {
        // A failed second page must not discard the first: only the initial
        // load has nothing worth keeping on screen.
        reportError("posts by hashtag", cause);
        if (page === 0) setPosts([]);
        setError(messageOf(cause, "Could not load these posts."));
      })
      .finally(() => setLoading(false));
  }, [tag, page]);

  return (
    <Shell title={`#${tag}`} subtitle="Every public post carrying this tag, newest first.">
      {error ? <Alert>{error}</Alert> : null}
      {loading && page === 0 ? <Loading rows={3} /> : null}

      {posts.map((post) => (
        <PostCard
          key={post.id}
          post={post}
          onRemoved={(id) => setPosts((existing) => existing.filter((row) => row.id !== id))}
        />
      ))}

      {!last ? (
        <Button variant="secondary" onClick={() => setPage((current) => current + 1)} disabled={loading}>
          {loading ? "Loading…" : "Load more"}
        </Button>
      ) : null}

      {!loading && !error && posts.length === 0 ? (
        <div className="panel">
          <Empty glyph="#" title={`Nothing tagged #${tag}`} hint="Be the first to post with this hashtag." />
        </div>
      ) : null}
    </Shell>
  );
}
