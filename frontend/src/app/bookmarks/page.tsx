"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Loading } from "@/components/ui";
import { useSession } from "@/lib/session";

/**
 * Saved items moved onto the profile, but the destination depends on who is
 * signed in — which a static rewrite in next.config cannot know. Hence a
 * client redirect rather than a config entry.
 */
export default function BookmarksRedirect() {
  const router = useRouter();
  const { ready, me } = useSession();

  useEffect(() => {
    if (!ready) return;
    router.replace(me?.username ? `/profile/${me.username}?tab=saved` : "/home");
  }, [ready, me, router]);

  return (
    <div style={{ maxWidth: 520, margin: "80px auto" }}>
      <Loading rows={3} />
    </div>
  );
}
