"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { compact } from "@/lib/format";
import type { ChannelCard, CommunityCard } from "@/lib/types";
import { Button, Empty, Loading } from "./ui";

/** The communities half of the inbox — spaces are conversations with more people in them. */
export function CommunitiesPanel() {
  const [communities, setCommunities] = useState<CommunityCard[]>([]);
  const [channels, setChannels] = useState<Record<string, ChannelCard[]>>({});
  const [open, setOpen] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [error, setError] = useState<string | null>(null);

  const load = () => {
    setLoading(true);
    api
      .communities()
      .then((result) => {
        setCommunities(result.content);
        setError(null);
      })
      .catch((cause) => {
        reportError("communities", cause);
        setCommunities([]);
        setError(messageOf(cause, "Could not load communities."));
      })
      .finally(() => setLoading(false));
  };

  useEffect(load, []);

  const expand = async (community: CommunityCard) => {
    const next = open === community.slug ? null : community.slug;
    setOpen(next);
    if (next && !channels[next]) {
      try {
        const list = await api.communityChannels(next);
        setChannels((existing) => ({ ...existing, [next]: list }));
      } catch (cause) {
        // Leaving `channels[next]` unset keeps the retry available on the next
        // expand rather than caching "this space has no channels".
        reportError("community channels", cause);
        setError(messageOf(cause, "Could not load that community's channels."));
      }
    }
  };

  const toggleMembership = async (community: CommunityCard) => {
    const joining = !community.member;
    setCommunities((existing) =>
      existing.map((row) =>
        row.id === community.id
          ? { ...row, member: joining, memberCount: row.memberCount + (joining ? 1 : -1) }
          : row,
      ),
    );
    try {
      if (joining) await api.joinCommunity(community.slug);
      else await api.leaveCommunity(community.slug);
    } catch (cause) {
      reportError("community membership", cause);
      setError(messageOf(cause, "Membership change failed"));
      load();
    }
  };

  const create = async () => {
    if (!name.trim()) return;
    try {
      const created = await api.createCommunity({
        name: name.trim(),
        description: description.trim() || undefined,
      });
      setCommunities((existing) => [created, ...existing]);
      setName("");
      setDescription("");
      setCreating(false);
    } catch (cause) {
      reportError("create community", cause);
      setError(messageOf(cause, "Could not create that community"));
    }
  };

  return (
    <>
      <div className="row">
        <span className="muted">
          {communities.length} space{communities.length === 1 ? "" : "s"}
        </span>
        <Button small onClick={() => setCreating((value) => !value)}>
          {creating ? "Cancel" : "Create community"}
        </Button>
      </div>

      {creating ? (
        <section className="panel form">
          <label className="label">
            Name
            <input
              className="field"
              value={name}
              maxLength={60}
              onChange={(event) => setName(event.target.value)}
              placeholder="Design nerds"
            />
          </label>
          <label className="label">
            Description
            <textarea
              className="textarea"
              value={description}
              maxLength={280}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="What is this space for?"
            />
          </label>
          <Button onClick={() => void create()} disabled={!name.trim()}>
            Create
          </Button>
        </section>
      ) : null}

      {error ? <div className="alert">{error}</div> : null}
      {loading ? <Loading rows={3} /> : null}

      <div className="grid cols-2">
        {communities.map((community) => (
          <article key={community.id} className="card" style={{ display: "grid", gap: 10 }}>
            <div className="row">
              <div>
                <h3>{community.name}</h3>
                <span className="muted" style={{ fontSize: "0.8rem" }}>
                  c/{community.slug} · {compact(community.memberCount)} members · {community.channelCount} channels
                </span>
              </div>
              <span className="badge" data-tone={community.visibility === "PUBLIC" ? "accent" : "warm"}>
                {community.visibility.toLowerCase()}
              </span>
            </div>

            {community.description ? <p className="muted">{community.description}</p> : null}

            <div className="inline">
              <Button
                small
                variant={community.member ? "secondary" : "primary"}
                onClick={() => void toggleMembership(community)}
              >
                {community.member ? "Leave" : "Join"}
              </Button>
              <Button small variant="ghost" onClick={() => void expand(community)}>
                {open === community.slug ? "Hide channels" : "Channels"}
              </Button>
              {community.role ? <span className="chip">{community.role.toLowerCase()}</span> : null}
            </div>

            {open === community.slug ? (
              <div className="list">
                {(channels[community.slug] ?? []).map((channel) => (
                  <div key={channel.id} className="list-item row">
                    <div>
                      <strong style={{ fontSize: "0.9rem" }}>#{channel.slug}</strong>
                      <div className="muted" style={{ fontSize: "0.78rem" }}>
                        {channel.description ?? channel.kind.toLowerCase()} · {compact(channel.memberCount)} members
                      </div>
                    </div>
                    {channel.member ? (
                      <span className="badge" data-tone="accent">
                        joined
                      </span>
                    ) : null}
                  </div>
                ))}
                {(channels[community.slug] ?? []).length === 0 ? (
                  <p className="muted" style={{ fontSize: "0.85rem" }}>
                    No channels yet.
                  </p>
                ) : null}
              </div>
            ) : null}
          </article>
        ))}
      </div>

      {!loading && communities.length === 0 ? (
        <div className="panel">
          <Empty glyph="◍" title="No communities yet" hint="Create the first one — you become its owner." />
        </div>
      ) : null}
    </>
  );
}
