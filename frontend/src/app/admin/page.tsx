"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Shell } from "@/components/shell";
import { Empty, Loading, Stat } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { compact, timeAgo } from "@/lib/format";
import type { Dashboard } from "@/lib/types";

export default function AdminPage() {
  const [dashboard, setDashboard] = useState<Dashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api
      .dashboard()
      .then(setDashboard)
      .catch((cause) => {
        reportError("admin dashboard", cause);
        setError(messageOf(cause, "Dashboard unavailable"));
      })
      .finally(() => setLoading(false));
  }, []);

  return (
    <Shell title="Admin" subtitle="Platform totals, open moderation load and the newest reports.">
      {loading ? <Loading rows={3} /> : null}
      {error ? <div className="alert">{error}</div> : null}

      {dashboard ? (
        <>
          <div className="stats">
            <Stat label="Users" value={compact(dashboard.users)} />
            <Stat label="Open reports" value={compact(dashboard.openReports)} />
            <Stat label="Communities" value={compact(dashboard.platform.communities)} />
            <Stat label="Channels" value={compact(dashboard.platform.channels)} />
          </div>

          <div className="stats">
            <Stat label="Posts" value={compact(dashboard.platform.posts)} />
            <Stat label="Videos" value={compact(dashboard.platform.videos)} />
            <Stat label="Shorts" value={compact(dashboard.platform.shorts)} />
            <Stat label="Comments" value={compact(dashboard.platform.comments)} />
          </div>

          <section className="panel">
            <div className="section-header">
              <div>
                <h2>Recent reports</h2>
                <p>Snapshot generated {timeAgo(dashboard.platform.generatedAt)}.</p>
              </div>
              <Link className="button secondary small" href="/moderation">
                Open review queue
              </Link>
            </div>

            <div className="list" style={{ marginTop: 14 }}>
              {dashboard.recentReports.map((report) => (
                <div key={report.id} className="list-item row">
                  <div>
                    <strong style={{ fontSize: "0.9rem" }}>{report.reason.replaceAll("_", " ").toLowerCase()}</strong>
                    <div className="muted" style={{ fontSize: "0.78rem" }}>
                      {report.targetType.toLowerCase()} · {timeAgo(report.createdAt)}
                    </div>
                  </div>
                  <span className="badge" data-tone={report.status === "PENDING" ? "warm" : "accent"}>
                    {report.status.toLowerCase()}
                  </span>
                </div>
              ))}
              {dashboard.recentReports.length === 0 ? (
                <p className="muted" style={{ fontSize: "0.86rem" }}>
                  No reports have been filed.
                </p>
              ) : null}
            </div>
          </section>
        </>
      ) : null}

      {!loading && !dashboard && !error ? (
        <div className="panel">
          <Empty glyph="☰" title="Nothing to show" hint="The dashboard returned no data." />
        </div>
      ) : null}
    </Shell>
  );
}
