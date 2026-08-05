"use client";

import { useEffect, useState } from "react";
import { ApiError, api } from "@/lib/api";

/**
 * Delete, for every kind of thing a user can author.
 *
 * <p>Delete was reported as "not working", and it was — in three separate ways
 * that all looked identical from the outside:
 *
 * <ul>
 *   <li>Posts had a Delete button whose handler discarded the promise. A 403 or
 *       a 404 rejected into nothing, so a failed delete and a successful one
 *       were the same silent non-event.</li>
 *   <li>The button called back to its parent to drop the row, but the two places
 *       that matter most — the lightbox and the home feed — never passed that
 *       callback. The request succeeded, the server deleted the row, and the
 *       card stayed on screen looking untouched until a manual reload.</li>
 *   <li>Videos and shorts had no delete affordance at all. The backend has
 *       exposed DELETE /videos/{id} and DELETE /shorts/{id} the whole time;
 *       nothing in the client ever called them.</li>
 * </ul>
 *
 * <p>So this component owns the whole interaction rather than leaving each
 * caller to reinvent it: confirm, disable while in flight, report what the
 * server actually said, and only then tell the parent to drop the item.
 */
export type OwnedKind = "post" | "video" | "short";

const LABEL: Record<OwnedKind, string> = {
  post: "post",
  video: "video",
  short: "short",
};

async function callDelete(kind: OwnedKind, id: string) {
  if (kind === "post") return api.deletePost(id);
  if (kind === "video") return api.deleteVideo(id);
  return api.deleteShort(id);
}

export function DeleteButton({
  kind,
  id,
  onDeleted,
  compact = false,
  className,
}: {
  kind: OwnedKind;
  id: string;
  /** Called only after the server confirms. Drop the item from your list here. */
  onDeleted?: (id: string) => void;
  /** Icon-only, for sitting on top of a thumbnail. */
  compact?: boolean;
  className?: string;
}) {
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // An armed confirm that stays armed forever is a trap — you come back to the
  // tab, click what you think is a normal button, and the item is gone.
  useEffect(() => {
    if (!confirming) return;
    const timer = setTimeout(() => setConfirming(false), 5000);
    return () => clearTimeout(timer);
  }, [confirming]);

  const run = async (event: React.MouseEvent) => {
    // These buttons sit inside cards that open a lightbox or navigate. Without
    // this, deleting also opens the thing you just deleted.
    event.preventDefault();
    event.stopPropagation();

    if (busy) return;
    if (!confirming) {
      setConfirming(true);
      setError(null);
      return;
    }

    setBusy(true);
    setError(null);
    try {
      await callDelete(kind, id);
      onDeleted?.(id);
    } catch (cause) {
      setConfirming(false);
      if (cause instanceof ApiError) {
        // 404 means it is already gone — which is the outcome the user wanted,
        // so treat it as success rather than showing an error about a thing
        // that no longer exists.
        if (cause.status === 404) {
          onDeleted?.(id);
          return;
        }
        setError(
          cause.status === 403
            ? `You can only delete your own ${LABEL[kind]}s.`
            : cause.status === 401
              ? "Your session expired — sign in again."
              : cause.message,
        );
      } else {
        setError("Could not reach the server. Check your connection.");
      }
    } finally {
      setBusy(false);
    }
  };

  const classes = ["delete-action"];
  if (compact) classes.push("compact");
  if (className) classes.push(className);

  return (
    <span className="delete-wrap">
      <button
        type="button"
        className={classes.join(" ")}
        data-armed={confirming}
        onClick={run}
        disabled={busy}
        aria-label={confirming ? `Confirm delete ${LABEL[kind]}` : `Delete ${LABEL[kind]}`}
        title={confirming ? "Click again to confirm" : `Delete ${LABEL[kind]}`}
      >
        {busy ? "…" : confirming ? (compact ? "✓?" : "Sure?") : compact ? "🗑" : "Delete"}
      </button>
      {error ? (
        <span className="delete-error" role="alert">
          {error}
        </span>
      ) : null}
    </span>
  );
}
