"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { Shell } from "@/components/shell";
import { Alert, Avatar, Button, Empty, Loading, Tabs } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import type { NotificationItem, NotificationPreferences } from "@/lib/types";

const PREF_LABELS: ReadonlyArray<readonly [keyof NotificationPreferences, string]> = [
  ["followers", "New followers"],
  ["uploads", "Uploads from creators I subscribe to"],
  ["reactions", "Reactions on my content"],
  ["comments", "Comments and replies"],
  ["mentions", "Mentions"],
  ["chatMessages", "Chat messages"],
  ["emailDigest", "Weekly email digest"],
];

export default function NotificationsPage() {
  const [tab, setTab] = useState<"all" | "unread" | "settings">("all");
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [prefs, setPrefs] = useState<NotificationPreferences | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setError(null);
    if (tab === "settings") {
      api
        .notificationPreferences()
        .then(setPrefs)
        .catch((cause) => {
          reportError("notification preferences", cause);
          setPrefs(null);
          setError(messageOf(cause, "Could not load your preferences."));
        });
      setLoading(false);
      return;
    }
    setLoading(true);
    api
      .notifications(0, tab === "unread")
      .then((result) => setItems(result.content))
      .catch((cause) => {
        reportError("notifications", cause);
        setItems([]);
        setError(messageOf(cause, "Could not load your notifications."));
      })
      .finally(() => setLoading(false));
  }, [tab]);

  /**
   * Every write here is applied to the screen first. That is only honest while
   * a rejected write is put back — otherwise the row stays read, or stays
   * deleted, until a reload contradicts it.
   */
  const markRead = async (item: NotificationItem) => {
    if (item.read) return;
    const previous = items;
    setItems((existing) => existing.map((row) => (row.id === item.id ? { ...row, read: true } : row)));
    try {
      await api.markNotificationRead(item.id);
    } catch (cause) {
      reportError("mark notification read", cause);
      setItems(previous);
    }
  };

  const markAll = async () => {
    const previous = items;
    setItems((existing) => existing.map((row) => ({ ...row, read: true })));
    try {
      await api.markAllNotificationsRead();
    } catch (cause) {
      reportError("mark all notifications read", cause);
      setItems(previous);
      setError(messageOf(cause, "Could not mark everything as read."));
    }
  };

  const remove = async (id: string) => {
    const previous = items;
    setItems((existing) => existing.filter((row) => row.id !== id));
    try {
      await api.deleteNotification(id);
    } catch (cause) {
      reportError("delete notification", cause);
      setItems(previous);
      setError(messageOf(cause, "Could not dismiss that notification."));
    }
  };

  const togglePref = async (key: keyof NotificationPreferences) => {
    if (!prefs) return;
    const next = { ...prefs, [key]: !prefs[key] };
    setPrefs(next);
    try {
      await api.updateNotificationPreferences({ [key]: next[key] });
    } catch (cause) {
      reportError("update notification preferences", cause);
      setPrefs(prefs);
      setError(messageOf(cause, "Could not save that preference."));
    }
  };

  return (
    <Shell width="narrow" title="Notifications" subtitle="Your inbox stays with your real account, in either identity mode.">
      <div className="row">
        <Tabs
          value={tab}
          options={[
            ["all", "All"],
            ["unread", "Unread"],
            ["settings", "Settings"],
          ]}
          onChange={setTab}
        />
        {tab !== "settings" ? (
          <Button variant="ghost" small onClick={() => void markAll()}>
            Mark all read
          </Button>
        ) : null}
      </div>

      {error ? <Alert>{error}</Alert> : null}
      {loading ? <Loading rows={4} /> : null}

      {tab === "settings" ? (
        <section className="panel list">
          {prefs ? (
            PREF_LABELS.map(([key, label]) => (
              <label key={key} className="list-item row" style={{ cursor: "pointer" }}>
                <span>{label}</span>
                <input type="checkbox" checked={prefs[key]} onChange={() => void togglePref(key)} />
              </label>
            ))
          ) : (
            <Empty title="Preferences unavailable" />
          )}
          <p className="muted" style={{ fontSize: "0.8rem" }}>
            Moderation actions and system messages are always delivered — they carry consequences.
          </p>
        </section>
      ) : (
        <div className="list">
          {items.map((item) => (
            <div
              key={item.id}
              className="list-item inline"
              style={{ opacity: item.read ? 0.62 : 1, flexWrap: "nowrap" }}
              onMouseEnter={() => void markRead(item)}
            >
              <Avatar name={item.actorHandle} anonymous={item.actorAnonymous} size={38} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontSize: "0.92rem" }}>
                  {item.message}
                  {item.groupCount > 1 ? <span className="badge" style={{ marginLeft: 8 }}>×{item.groupCount}</span> : null}
                </div>
                <div className="muted" style={{ fontSize: "0.77rem" }}>
                  {item.type.replaceAll("_", " ").toLowerCase()} · {timeAgo(item.createdAt)}
                </div>
              </div>
              {item.targetUrl ? (
                <Link className="badge" href={item.targetUrl}>
                  View
                </Link>
              ) : null}
              <Button variant="ghost" small onClick={() => void remove(item.id)}>
                ×
              </Button>
            </div>
          ))}

          {!loading && items.length === 0 ? (
            <div className="panel">
              <Empty glyph="◔" title="Nothing here" hint="Follows, reactions, comments and mentions land here." />
            </div>
          ) : null}
        </div>
      )}
    </Shell>
  );
}
