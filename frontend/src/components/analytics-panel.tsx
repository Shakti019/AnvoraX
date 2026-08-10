"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { reportError } from "@/lib/errors";
import { compact } from "@/lib/format";
import { useSession } from "@/lib/session";
import type { CreatorAnalytics, PlatformAnalytics } from "@/lib/types";
import { Empty, Loading, Stat } from "./ui";

/**
 * Creator analytics.
 *
 * <p>Like saved items, these describe one account rather than a destination, so
 * they belong on that account's profile. The platform-wide block underneath is
 * staff-only and simply does not render for anyone else.
 */
export function AnalyticsPanel() {
  const { me } = useSession();
  const isStaff = (me?.roles ?? []).some((role) => role === "ROLE_ADMIN" || role === "ROLE_MODERATOR");

  const [mine, setMine] = useState<CreatorAnalytics | null>(null);
  const [platform, setPlatform] = useState<PlatformAnalytics | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api
      .creatorAnalytics()
      .then(setMine)
      .catch((cause) => {
        reportError("creator analytics", cause);
        setMine(null);
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    if (!isStaff) return;
    api
      .platformAnalytics()
      .then(setPlatform)
      .catch((cause) => {
        reportError("platform analytics", cause);
        setPlatform(null);
      });
  }, [isStaff]);

  const peak = Math.max(1, ...(mine?.topSignals ?? []).map((signal) => signal.value));

  return (
    <>
      {loading ? <Loading rows={2} /> : null}

      {mine ? (
        <>
          <div className="stats">
            <Stat label="Followers" value={compact(mine.followers)} />
            <Stat label="Following" value={compact(mine.following)} />
            <Stat label="Posts" value={compact(mine.posts)} />
            <Stat label="Communities" value={compact(mine.communities)} />
          </div>

          <div className="stats">
            <Stat label="Videos" value={compact(mine.videos)} />
            <Stat label="Shorts" value={compact(mine.shorts)} />
            <Stat label="Stories" value={compact(mine.stories)} />
            <Stat label="Comments" value={compact(mine.comments)} />
          </div>

          <section className="panel">
            <div className="section-header">
              <div>
                <h2>Top signals</h2>
                <p>Which surfaces carry your reach right now.</p>
              </div>
              <span className="badge" data-tone="accent">
                @{mine.handle}
              </span>
            </div>

            <div className="list" style={{ marginTop: 14 }}>
              {mine.topSignals.map((signal) => (
                <div key={signal.label} style={{ display: "grid", gap: 6 }}>
                  <div className="row">
                    <span style={{ fontWeight: 700, fontSize: "0.88rem" }}>{signal.label}</span>
                    <span className="muted" style={{ fontSize: "0.82rem" }}>
                      {compact(signal.value)}
                    </span>
                  </div>
                  {/* A bar chart drawn in plain CSS — the app ships no chart library. */}
                  <div style={{ height: 8, borderRadius: 999, background: "var(--bg-tint)", overflow: "hidden" }}>
                    <div
                      style={{
                        width: `${Math.round((signal.value / peak) * 100)}%`,
                        height: "100%",
                        background: "var(--flame-grad)",
                      }}
                    />
                  </div>
                </div>
              ))}
              {mine.topSignals.length === 0 ? (
                <p className="muted" style={{ fontSize: "0.86rem" }}>
                  Publish something and the signals start filling in.
                </p>
              ) : null}
            </div>
          </section>
        </>
      ) : null}

      {!loading && !mine ? (
        <div className="panel">
          <Empty glyph="◫" title="No analytics yet" hint="Analytics appear once you have published content." />
        </div>
      ) : null}

      {platform ? (
        <section className="panel">
          <div className="section-header">
            <div>
              <h2>Platform</h2>
              <p>Staff view — totals across every module.</p>
            </div>
            <span className="badge" data-tone="warm">
              staff
            </span>
          </div>
          <div className="stats" style={{ marginTop: 14 }}>
            <Stat label="Users" value={compact(platform.users)} />
            <Stat label="Posts" value={compact(platform.posts)} />
            <Stat label="Videos" value={compact(platform.videos)} />
            <Stat label="Shorts" value={compact(platform.shorts)} />
          </div>
          <div className="stats" style={{ marginTop: 12 }}>
            <Stat label="Communities" value={compact(platform.communities)} />
            <Stat label="Channels" value={compact(platform.channels)} />
            <Stat label="Stories" value={compact(platform.stories)} />
            <Stat label="Open reports" value={compact(platform.pendingReports)} />
          </div>
        </section>
      ) : null}
    </>
  );
}
