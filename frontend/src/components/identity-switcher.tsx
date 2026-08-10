"use client";

import { useState } from "react";
import { messageOf, reportError } from "@/lib/errors";
import { useSession } from "@/lib/session";
import { Avatar } from "./ui";
import type { IdentityMode } from "@/lib/types";

/**
 * The visible proof the Dual Identity System works: flipping the track calls
 * POST /identity/switch and swaps the stored access token. The refresh token is
 * untouched, because it stays bound to the real account in either mode.
 */
export function IdentitySwitcher() {
  const { me, identity, mode, switchMode, logout } = useSession();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!me) return null;

  const flip = async (next: IdentityMode) => {
    if (next === mode || busy) return;
    setBusy(true);
    setError(null);
    try {
      await switchMode(next);
    } catch (cause) {
      reportError("switch identity", cause);
      setError(messageOf(cause, "Could not switch identity"));
    } finally {
      setBusy(false);
    }
  };

  const anonHandle = identity?.anonymousIdentity?.handle;

  return (
    <div className="identity-switch">
      <div className="inline" style={{ gap: 10, flexWrap: "nowrap" }}>
        <Avatar name={me.handle} url={me.avatarUrl} anonymous={mode === "ANONYMOUS"} size={38} />
        <div style={{ minWidth: 0 }}>
          <div style={{ fontWeight: 700, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
            {me.displayName ?? me.handle}
          </div>
          <div className="muted" style={{ fontSize: "0.78rem", margin: 0 }}>
            @{me.handle}
          </div>
        </div>
      </div>

      <div className="switch-track">
        <button type="button" data-active={mode === "PUBLIC"} data-mode="PUBLIC" onClick={() => flip("PUBLIC")}>
          Public
        </button>
        <button
          type="button"
          data-active={mode === "ANONYMOUS"}
          data-mode="ANONYMOUS"
          onClick={() => flip("ANONYMOUS")}
        >
          Anonymous
        </button>
      </div>

      <p className="muted" style={{ fontSize: "0.76rem", margin: 0 }}>
        {mode === "ANONYMOUS"
          ? "Posting as your pseudonym. Your account is never shown."
          : anonHandle
            ? `Shadow identity ready: ${anonHandle}`
            : "Switching creates your shadow identity."}
      </p>

      {error ? <div className="alert">{error}</div> : null}

      <button type="button" className="button ghost small" onClick={() => void logout()}>
        Sign out
      </button>
    </div>
  );
}
