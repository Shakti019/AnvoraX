"use client";

import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { ChatPanel } from "@/components/chat-panel";
import { CommunitiesPanel } from "@/components/communities-panel";
import { Shell } from "@/components/shell";
import { Loading, Tabs } from "@/components/ui";

type Tab = "chats" | "communities";

/**
 * Messages and communities, one page.
 *
 * <p>Both are "places people talk to you", they were two nav entries competing
 * for the same attention, and neither is a destination you browse — you go there
 * because something is waiting. One envelope icon in the corner with one unread
 * count says that far better than two permanent links did.
 */
function InboxBody() {
  const params = useSearchParams();
  const [tab, setTab] = useState<Tab>("chats");

  // ?tab=communities keeps the old /communities links working after the merge.
  useEffect(() => {
    if (params.get("tab") === "communities") setTab("communities");
  }, [params]);

  return (
    <Shell
      title="Inbox"
      subtitle="Direct messages and the spaces you are part of. Everything here is attributed to your active identity."
    >
      <Tabs
        value={tab}
        options={[
          ["chats", "Messages"],
          ["communities", "Communities"],
        ]}
        onChange={setTab}
      />

      {tab === "chats" ? <ChatPanel /> : <CommunitiesPanel />}
    </Shell>
  );
}

export default function InboxPage() {
  // useSearchParams opts the tree into client rendering; the boundary is what
  // keeps `next build` from failing on the static prerender pass.
  return (
    <Suspense fallback={<Loading rows={4} />}>
      <InboxBody />
    </Suspense>
  );
}
