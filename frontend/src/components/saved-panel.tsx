"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import type { BookmarkResponse } from "@/lib/types";
import { Alert, Button, Empty, Loading } from "./ui";

/**
 * Saved items.
 *
 * <p>This is account state, not a place — what you bookmarked is only ever
 * interesting on your own profile, so that is where it lives rather than as a
 * permanent entry in everybody's navigation.
 */
export function SavedPanel() {
  const [collections, setCollections] = useState<string[]>([]);
  const [active, setActive] = useState<string | null>(null);
  const [items, setItems] = useState<BookmarkResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api
      .bookmarkCollections()
      .then(setCollections)
      .catch((cause) => {
        // Only the filter chips: the list below still loads without them.
        reportError("bookmark collections", cause);
        setCollections([]);
      });
  }, []);

  useEffect(() => {
    setLoading(true);
    setError(null);
    api
      .bookmarks(active ?? undefined)
      .then((result) => setItems(result.content))
      .catch((cause) => {
        // An empty list and a failed request look identical on screen, and one
        // of them means the user's saved items are still there.
        reportError("bookmarks", cause);
        setItems([]);
        setError(messageOf(cause, "Could not load your saved items."));
      })
      .finally(() => setLoading(false));
  }, [active]);

  const remove = async (item: BookmarkResponse) => {
    const previous = items;
    setItems((existing) => existing.filter((row) => row.id !== item.id));
    try {
      await api.removeBookmark(item.contentType, item.contentId);
    } catch (cause) {
      // The row is still bookmarked server-side; leaving it hidden would only
      // resurrect it on the next visit with no explanation.
      reportError("remove bookmark", cause);
      setItems(previous);
      setError(messageOf(cause, "Could not remove that item."));
    }
  };

  return (
    <>
      {collections.length > 0 ? (
        <div className="chip-row">
          <button
            type="button"
            className="chip"
            data-active={active === null}
            style={{ cursor: "pointer" }}
            onClick={() => setActive(null)}
          >
            All
          </button>
          {collections.map((name) => (
            <button
              key={name}
              type="button"
              className="chip"
              data-active={active === name}
              style={{ cursor: "pointer" }}
              onClick={() => setActive(name)}
            >
              {name}
            </button>
          ))}
        </div>
      ) : null}

      {error ? <Alert>{error}</Alert> : null}
      {loading ? <Loading rows={3} /> : null}

      <div className="list">
        {items.map((item) => (
          <div key={item.id} className="list-item row">
            <div>
              <span className="badge" data-tone="accent">
                {item.contentType.toLowerCase()}
              </span>
              <div style={{ marginTop: 6, fontFamily: "monospace", fontSize: "0.82rem" }}>{item.contentId}</div>
              <div className="muted" style={{ fontSize: "0.77rem" }}>
                {item.collection ?? "default"} · saved {timeAgo(item.createdAt)}
              </div>
            </div>
            <Button variant="ghost" small onClick={() => void remove(item)}>
              Remove
            </Button>
          </div>
        ))}

        {!loading && items.length === 0 ? (
          <div className="panel">
            <Empty glyph="❏" title="Nothing saved" hint="Tap the bookmark icon on any post to keep it here." />
          </div>
        ) : null}
      </div>
    </>
  );
}
