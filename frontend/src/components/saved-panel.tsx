"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { timeAgo } from "@/lib/format";
import type { BookmarkResponse } from "@/lib/types";
import { Button, Empty, Loading } from "./ui";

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

  useEffect(() => {
    api.bookmarkCollections().then(setCollections).catch(() => setCollections([]));
  }, []);

  useEffect(() => {
    setLoading(true);
    api
      .bookmarks(active ?? undefined)
      .then((result) => setItems(result.content))
      .catch(() => setItems([]))
      .finally(() => setLoading(false));
  }, [active]);

  const remove = async (item: BookmarkResponse) => {
    setItems((existing) => existing.filter((row) => row.id !== item.id));
    await api.removeBookmark(item.contentType, item.contentId).catch(() => undefined);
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
