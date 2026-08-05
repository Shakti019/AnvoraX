"use client";

import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { useSession } from "@/lib/session";
import { Loading } from "@/components/ui";

export default function IndexPage() {
  const router = useRouter();
  const { ready, signedIn } = useSession();

  useEffect(() => {
    if (!ready) return;
    router.replace(signedIn ? "/home" : "/login");
  }, [ready, signedIn, router]);

  return (
    <div className="app-shell">
      <div style={{ maxWidth: 520, margin: "80px auto" }}>
        <Loading rows={3} />
      </div>
    </div>
  );
}
