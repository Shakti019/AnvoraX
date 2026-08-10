"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useState, type FormEvent } from "react";
import { Shell } from "@/components/shell";
import { Alert, Button, Empty, Loading } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import type { SearchHit } from "@/lib/types";

/** Where a hit points, per content type. Unknown types stay unlinked. */
function hrefOf(hit: SearchHit): string | null {
  switch (hit.type) {
    case "USER":
      return `/profile/${hit.title.replace(/^@/, "")}`;
    case "HASHTAG":
      return `/hashtag/${hit.title.replace(/^#/, "")}`;
    case "VIDEO":
      return "/videos";
    case "SHORT":
      return "/shorts";
    case "COMMUNITY":
      return "/communities";
    default:
      return null;
  }
}

function HitRow({ hit }: { hit: SearchHit }) {
  const href = hrefOf(hit);
  const body = (
    <>
      <div className="row">
        <strong style={{ fontSize: "0.95rem" }}>{hit.title}</strong>
        <span className="badge">{hit.type.toLowerCase()}</span>
      </div>
      {hit.snippet ? (
        <p className="muted" style={{ fontSize: "0.86rem" }}>
          {hit.snippet}
        </p>
      ) : null}
      <div className="muted" style={{ fontSize: "0.77rem" }}>
        {hit.authorHandle ? `@${hit.authorHandle} · ` : ""}
        {hit.createdAt ? timeAgo(hit.createdAt) : "trending now"}
      </div>
    </>
  );
  return href ? (
    <Link className="list-item" href={href}>
      {body}
    </Link>
  ) : (
    <div className="list-item">{body}</div>
  );
}

function SearchView() {
  const params = useSearchParams();
  const initial = params.get("q") ?? "";

  const [query, setQuery] = useState(initial);
  const [hits, setHits] = useState<SearchHit[] | null>(null);
  const [trending, setTrending] = useState<SearchHit[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api
      .trending()
      .then((result) => setTrending(result.trending))
      .catch((cause) => {
        // Side rail only — the search box still works without suggestions.
        reportError("trending", cause);
        setTrending([]);
      });
  }, []);

  const search = useCallback((term: string) => {
    if (!term.trim()) return;
    setLoading(true);
    setError(null);
    api
      .search(term.trim())
      .then((result) => setHits(result.hits))
      .catch((cause) => {
        // "No matches" is a claim about the index. A failed search has not
        // earned the right to make it.
        reportError("search", cause);
        setHits(null);
        setError(messageOf(cause, "Search is unavailable right now."));
      })
      .finally(() => setLoading(false));
  }, []);

  // The app bar navigates here with ?q=…, so the query in the URL runs itself.
  useEffect(() => {
    if (initial) {
      setQuery(initial);
      search(initial);
    }
  }, [initial, search]);

  const run = (event: FormEvent) => {
    event.preventDefault();
    search(query);
  };

  return (
    <Shell
      title="Search"
      subtitle="Users, posts, videos, shorts, communities and hashtags — one ranked index."
      aside={
        <section className="panel">
          <h3>Trending</h3>
          <div className="chip-row" style={{ marginTop: 10 }}>
            {trending.map((hit) => (
              <button
                key={`${hit.type}:${hit.id}`}
                type="button"
                className="chip"
                style={{ cursor: "pointer" }}
                onClick={() => {
                  setQuery(hit.title);
                  search(hit.title);
                }}
              >
                {hit.title}
              </button>
            ))}
            {trending.length === 0 ? <span className="muted">Nothing trending yet.</span> : null}
          </div>
        </section>
      }
    >
      <form className="panel inline" style={{ flexWrap: "nowrap" }} onSubmit={run}>
        <input
          className="field"
          placeholder="Search AnvoraX…"
          value={query}
          autoFocus
          onChange={(event) => setQuery(event.target.value)}
        />
        <Button type="submit" disabled={!query.trim()}>
          Search
        </Button>
      </form>

      {error ? <Alert>{error}</Alert> : null}
      {loading ? <Loading rows={4} /> : null}

      {hits !== null && !loading ? (
        hits.length > 0 ? (
          <div className="list">
            {hits.map((hit) => (
              <HitRow key={`${hit.type}:${hit.id}`} hit={hit} />
            ))}
          </div>
        ) : (
          <div className="panel">
            <Empty glyph="⌕" title="No matches" hint={`Nothing indexed for "${query}" yet.`} />
          </div>
        )
      ) : null}

      {hits === null && !loading && !error ? (
        <div className="panel">
          <Empty glyph="⌕" title="Search everything" hint="Handles, captions, titles, hashtags and communities." />
        </div>
      ) : null}
    </Shell>
  );
}

// useSearchParams needs a Suspense boundary for the static prerender to succeed.
export default function SearchPage() {
  return (
    <Suspense fallback={null}>
      <SearchView />
    </Suspense>
  );
}
