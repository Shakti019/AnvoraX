"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Loading } from "@/components/ui";
import { useSession } from "@/lib/session";

/** Same reasoning as /bookmarks: the target is the signed-in user's own profile. */
export default function AnalyticsRedirect() {
  const router = useRouter();
  const { ready, me } = useSession();

  useEffect(() => {
    if (!ready) return;
    router.replace(me?.username ? `/profile/${me.username}?tab=analytics` : "/home");
  }, [ready, me, router]);

  return (
    <div style={{ maxWidth: 520, margin: "80px auto" }}>
      <Loading rows={3} />
    </div>
  );
}
