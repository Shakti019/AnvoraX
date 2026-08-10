"use client";

import { useEffect, useState } from "react";
import { Shell } from "@/components/shell";
import { Button, Empty, Loading, Tabs } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import type { ReportCard } from "@/lib/types";

const DECISIONS = ["DISMISSED", "CONTENT_REMOVED", "USER_WARNED", "USER_SUSPENDED"] as const;

export default function ModerationPage() {
  const [tab, setTab] = useState<"queue" | "reveal">("queue");
  const [reports, setReports] = useState<ReportCard[]>([]);
  const [loading, setLoading] = useState(true);
  const [note, setNote] = useState<Record<string, string>>({});
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [identityId, setIdentityId] = useState("");
  const [justification, setJustification] = useState("");
  const [revealed, setRevealed] = useState<Record<string, string> | null>(null);

  useEffect(() => {
    if (tab !== "queue") return;
    setLoading(true);
    api
      .reviewQueue()
      .then((result) => setReports(result.content))
      .catch((cause) => {
        // An empty queue means "nothing to moderate"; a failed fetch does not.
        reportError("review queue", cause);
        setReports([]);
        setError(messageOf(cause, "Could not load the review queue."));
      })
      .finally(() => setLoading(false));
  }, [tab]);

  const resolve = async (report: ReportCard, decision: string) => {
    setError(null);
    try {
      const updated = await api.resolveReport(report.id, { decision, note: note[report.id]?.trim() || undefined });
      setReports((existing) => existing.filter((row) => row.id !== updated.id));
      setMessage(`Report ${report.id.slice(0, 8)} resolved as ${decision.toLowerCase().replace("_", " ")}.`);
    } catch (cause) {
      reportError("resolve report", cause);
      setError(messageOf(cause, "Could not resolve that report"));
    }
  };

  const reveal = async () => {
    setError(null);
    setRevealed(null);
    try {
      const result = await api.deAnonymize({
        anonymousIdentityId: identityId.trim(),
        justification: justification.trim(),
      });
      setRevealed(result);
    } catch (cause) {
      reportError("de-anonymize", cause);
      setError(messageOf(cause, "De-anonymization refused"));
    }
  };

  return (
    <Shell title="Moderation" subtitle="Review reports and, when justified, resolve an anonymous handle to its owner.">
      <Tabs
        value={tab}
        options={[
          ["queue", "Review queue"],
          ["reveal", "De-anonymize"],
        ]}
        onChange={setTab}
      />

      {error ? <div className="alert">{error}</div> : null}
      {message ? (
        <div className="alert" data-tone="ok">
          {message}
        </div>
      ) : null}

      {tab === "queue" ? (
        <>
          {loading ? <Loading rows={3} /> : null}

          <div className="list">
            {reports.map((report) => (
              <article key={report.id} className="card" style={{ display: "grid", gap: 10 }}>
                <div className="row">
                  <div>
                    <strong>{report.reason.replaceAll("_", " ").toLowerCase()}</strong>
                    <div className="muted" style={{ fontSize: "0.79rem" }}>
                      {report.targetType.toLowerCase()} · {report.targetId} · reported {timeAgo(report.createdAt)}
                    </div>
                  </div>
                  <span className="badge" data-tone={report.status === "PENDING" ? "warm" : "accent"}>
                    {report.status.toLowerCase()}
                  </span>
                </div>

                {report.details ? <p className="muted">{report.details}</p> : null}

                <input
                  className="field"
                  placeholder="Moderator note (stored on the audit trail)"
                  value={note[report.id] ?? ""}
                  onChange={(event) => setNote((existing) => ({ ...existing, [report.id]: event.target.value }))}
                />

                <div className="inline">
                  {DECISIONS.map((decision) => (
                    <Button
                      key={decision}
                      small
                      variant={decision === "DISMISSED" ? "secondary" : decision === "USER_SUSPENDED" ? "danger" : "primary"}
                      onClick={() => void resolve(report, decision)}
                    >
                      {decision.replaceAll("_", " ").toLowerCase()}
                    </Button>
                  ))}
                </div>
              </article>
            ))}
          </div>

          {!loading && reports.length === 0 ? (
            <div className="panel">
              <Empty glyph="⚑" title="Queue is clear" hint="Nothing is waiting for review." />
            </div>
          ) : null}
        </>
      ) : (
        <section className="panel form">
          <div className="alert" data-tone="ok">
            Every resolution is written to the audit log with your user id, the justification and a timestamp. There is
            no unlogged path to a real account.
          </div>
          <label className="label">
            Anonymous identity id
            <input
              className="field"
              value={identityId}
              onChange={(event) => setIdentityId(event.target.value)}
              placeholder="uuid of the anonymous identity"
            />
          </label>
          <label className="label">
            Justification
            <textarea
              className="textarea"
              value={justification}
              onChange={(event) => setJustification(event.target.value)}
              placeholder="Why this reveal is necessary — required, and permanently recorded."
            />
          </label>
          <Button
            variant="danger"
            onClick={() => void reveal()}
            disabled={!identityId.trim() || justification.trim().length < 10}
          >
            Resolve to real account
          </Button>

          {revealed ? (
            <div className="list">
              {Object.entries(revealed).map(([key, value]) => (
                <div key={key} className="list-item row">
                  <span className="muted">{key}</span>
                  <strong style={{ fontFamily: "monospace", fontSize: "0.84rem" }}>{value}</strong>
                </div>
              ))}
            </div>
          ) : null}
        </section>
      )}
    </Shell>
  );
}
