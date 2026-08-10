"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState, type ReactNode } from "react";
import { api, tokens } from "@/lib/api";
import { reportError } from "@/lib/errors";
import { useSession } from "@/lib/session";
import { IdentitySwitcher } from "./identity-switcher";
import { Avatar, Loading } from "./ui";

/**
 * The app frame.
 *
 * <p>There is no navigation rail. Home, Explore and Videos are one feed now, so
 * a rail listing them would have been three links to the same page; Saved and
 * Analytics belong to an account, so they live on the account's own profile;
 * and chat, communities and notifications are inbox surfaces, which is what the
 * corner icons are for. What is left is a single app bar over the full width of
 * the screen, which is also what gives the feed enough room to run a real grid.
 *
 * <p>`width` controls the content measure: `feed` is edge-to-edge for the grid,
 * `page` is a comfortable reading column, `narrow` is for forms.
 */
export function Shell({
  title,
  subtitle,
  actions,
  aside,
  width = "page",
  className,
  children,
}: {
  title: string;
  subtitle?: string;
  actions?: ReactNode;
  aside?: ReactNode;
  width?: "feed" | "page" | "narrow";
  className?: string;
  children: ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const { ready, signedIn, me, mode } = useSession();
  const [unread, setUnread] = useState(0);
  const [inboxUnread, setInboxUnread] = useState(0);
  const [query, setQuery] = useState("");
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    if (ready && !signedIn) router.replace("/login");
  }, [ready, signedIn, router]);

  useEffect(() => {
    if (!signedIn) return;
    let cancelled = false;
    const poll = () => {
      api
        .unreadCount()
        .then((result) => !cancelled && setUnread(result.unread))
        .catch((cause) => reportError("unread count", cause));
      // The inbox badge counts unread messages, which the API only exposes per
      // conversation — so the sum is computed here rather than round-tripped.
      api
        .conversations()
        .then((result) => {
          if (cancelled) return;
          setInboxUnread(result.content.reduce((total, thread) => total + thread.unreadCount, 0));
        })
        .catch((cause) => reportError("inbox unread count", cause));
    };
    poll();
    const timer = setInterval(poll, 45_000);
    return () => {
      cancelled = true;
      clearInterval(timer);
    };
  }, [signedIn, pathname]);

  // A click anywhere else should dismiss the account menu, the way every
  // other app bar behaves — otherwise it hangs around over the next page.
  useEffect(() => {
    if (!menuOpen) return;
    const close = () => setMenuOpen(false);
    window.addEventListener("click", close);
    return () => window.removeEventListener("click", close);
  }, [menuOpen]);

  useEffect(() => setMenuOpen(false), [pathname]);

  if (!ready || !signedIn) {
    return (
      <div className={`app-shell ${className ?? ""}`.trim()}>
        <div style={{ maxWidth: 520, margin: "80px auto" }}>
          <Loading rows={4} />
        </div>
      </div>
    );
  }

  const isStaff = (me?.roles ?? []).some((role) => role === "ROLE_ADMIN" || role === "ROLE_MODERATOR");
  const profileHref = mode === "PUBLIC" && me?.username ? `/profile/${me.username}` : null;

  const signOut = async () => {
    const refresh = tokens.refresh();
    // Best effort: a failed revoke must not keep the user signed in locally.
    if (refresh) await api.logout(refresh).catch((cause) => reportError("refresh token revoke", cause));
    tokens.clear();
    router.replace("/login");
  };

  return (
    <div className={`app-shell ${className ?? ""}`.trim()}>
      <header className="topbar">
        <Link href="/home" className="brand">
          Anvora<span>X</span>
        </Link>

        <form
          className="topsearch"
          onSubmit={(event) => {
            event.preventDefault();
            if (query.trim()) router.push(`/search?q=${encodeURIComponent(query.trim())}`);
          }}
        >
          <span className="glyph">⌕</span>
          <input
            placeholder="Search people, posts, videos, communities"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </form>

        <div className="topactions">
          {actions ? <div className="topaction-slot">{actions}</div> : null}

          <Link
            href="/inbox"
            className="icon-button"
            data-active={pathname.startsWith("/inbox")}
            aria-label="Inbox — messages and communities"
            title="Inbox"
          >
            ✉{inboxUnread > 0 ? <span className="dot-badge">{inboxUnread > 9 ? "9+" : inboxUnread}</span> : null}
          </Link>

          <Link
            href="/notifications"
            className="icon-button"
            data-active={pathname.startsWith("/notifications")}
            aria-label="Notifications"
            title="Notifications"
          >
            ◔{unread > 0 ? <span className="dot-badge">{unread > 9 ? "9+" : unread}</span> : null}
          </Link>

          <div className="account">
            <button
              type="button"
              className="account-trigger"
              onClick={(event) => {
                event.stopPropagation();
                setMenuOpen((open) => !open);
              }}
              aria-label="Account"
            >
              <Avatar name={me?.handle} url={me?.avatarUrl} anonymous={mode === "ANONYMOUS"} size={34} />
            </button>
            {menuOpen ? (
              <div className="account-menu" onClick={(event) => event.stopPropagation()}>
                <div className="who">
                  <strong>{me?.displayName ?? me?.handle}</strong>
                  <span className="muted">@{me?.handle}</span>
                </div>
                <IdentitySwitcher />
                {profileHref ? <Link href={profileHref}>Your profile</Link> : null}
                {profileHref ? <Link href={`${profileHref}?tab=saved`}>Saved</Link> : null}
                {profileHref ? <Link href={`${profileHref}?tab=analytics`}>Your analytics</Link> : null}
                {isStaff ? <Link href="/moderation">Moderation</Link> : null}
                {isStaff ? <Link href="/admin">Admin</Link> : null}
                <button type="button" className="danger" onClick={() => void signOut()}>
                  Sign out
                </button>
              </div>
            ) : null}
          </div>
        </div>
      </header>

      <div className="layout" data-width={width} data-aside={aside ? "true" : "false"}>
        <main className="content">
          {title ? (
            <div className="page-head">
              <div>
                <h1>{title}</h1>
                {subtitle ? <p className="muted">{subtitle}</p> : null}
              </div>
              {actions ? <div className="inline">{actions}</div> : null}
            </div>
          ) : null}
          {children}
        </main>

        {aside ? <aside className="aside">{aside}</aside> : null}
      </div>

      {/* Mobile keeps a bottom bar because thumb-reach beats a hamburger, but it
          carries only the five surfaces that still exist after the merge. */}
      <nav className="tabbar">
        <Link href="/home" data-active={pathname.startsWith("/home")}>
          <span>⌂</span>Home
        </Link>
        <Link href="/search" data-active={pathname.startsWith("/search")}>
          <span>⌕</span>Search
        </Link>
        <Link href="/create" className="tabbar-create" data-active={pathname.startsWith("/create")}>
          <span>＋</span>Create
        </Link>
        <Link href="/inbox" data-active={pathname.startsWith("/inbox")}>
          <span>✉</span>Inbox
          {inboxUnread > 0 ? <i className="tabdot" /> : null}
        </Link>
        <Link href={profileHref ?? "/home"} data-active={pathname.startsWith("/profile")}>
          <span>◉</span>You
        </Link>
      </nav>
    </div>
  );
}
