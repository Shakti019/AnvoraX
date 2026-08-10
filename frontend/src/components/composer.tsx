"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { formatBytes, kindOf } from "@/lib/media";
import { useSession } from "@/lib/session";
import type { PostResponse, UploadLimits, Visibility } from "@/lib/types";
import { Alert, Avatar, Button } from "./ui";

const MAX = 5000;

const VISIBILITIES: ReadonlyArray<readonly [Visibility, string]> = [
  ["PUBLIC", "Everyone"],
  ["FOLLOWERS", "Followers"],
  ["PRIVATE", "Only me"],
];

/** A staged attachment: uploaded already, but shown as a real thumbnail. */
type Attachment = { key: string; url: string; kind: string; name: string };

export function Composer({ onPosted }: { onPosted: (post: PostResponse) => void }) {
  const { me, mode } = useSession();
  const fileInput = useRef<HTMLInputElement>(null);

  const [text, setText] = useState("");
  const [visibility, setVisibility] = useState<Visibility>("PUBLIC");
  const [attachments, setAttachments] = useState<Attachment[]>([]);
  const [limits, setLimits] = useState<UploadLimits | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.uploadLimits().then(setLimits).catch((cause) => reportError("upload limits", cause));
  }, []);

  const attach = async (files: FileList | null) => {
    if (!files?.length) return;
    setError(null);

    // Checking the ceiling here means a 400 MB clip is refused instantly
    // instead of after a long upload that ends in a 413.
    const accepted: File[] = [];
    for (const file of Array.from(files)) {
      const kind = kindOf(file);
      const limit = limits
        ? kind === "IMAGE"
          ? limits.image
          : kind === "VIDEO"
            ? limits.video
            : kind === "AUDIO"
              ? limits.audio
              : limits.file
        : Number.POSITIVE_INFINITY;
      if (file.size > limit) {
        setError(`${file.name} is ${formatBytes(file.size)} — the limit for ${kind.toLowerCase()} is ${formatBytes(limit)}.`);
        continue;
      }
      accepted.push(file);
    }
    if (accepted.length === 0) return;

    setBusy(true);
    try {
      const uploaded = await Promise.all(accepted.map((file) => api.upload(file, "posts")));
      setAttachments((current) => [
        ...current,
        ...uploaded.map((item, index) => ({
          key: item.key,
          url: item.url,
          kind: item.kind,
          name: accepted[index].name,
        })),
      ]);
    } catch (cause) {
      reportError("media upload", cause);
      setError(messageOf(cause, "Upload failed"));
    } finally {
      setBusy(false);
      if (fileInput.current) fileInput.current.value = "";
    }
  };

  const publish = async () => {
    if (!text.trim() && attachments.length === 0) return;
    setBusy(true);
    setError(null);
    try {
      const post = await api.createPost({
        text: text.trim() || undefined,
        mediaKeys: attachments.length ? attachments.map((item) => item.key) : undefined,
        visibility,
      });
      onPosted(post);
      setText("");
      setAttachments([]);
    } catch (cause) {
      // The moderation gate answers 422 CONTENT_BLOCKED; surface its reason verbatim.
      reportError("create post", cause);
      setError(messageOf(cause, "Could not publish"));
    } finally {
      setBusy(false);
    }
  };

  const remaining = MAX - text.length;

  return (
    <section className="panel composer">
      <div className="top">
        <Avatar name={me?.handle} url={me?.avatarUrl} anonymous={mode === "ANONYMOUS"} size={44} />
        <textarea
          className="textarea"
          style={{ flex: 1 }}
          maxLength={MAX}
          placeholder={mode === "ANONYMOUS" ? `Post anonymously as ${me?.handle}…` : "What's happening?"}
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
      </div>

      {attachments.length > 0 ? (
        <div className="filmstrip">
          {attachments.map((item) => (
            <div key={item.key} className="frame" data-active="true">
              {item.kind === "IMAGE" ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img src={item.url} alt={item.name} />
              ) : item.kind === "VIDEO" ? (
                <video src={item.url} muted preload="metadata" style={{ width: "100%", height: "100%", objectFit: "cover" }} />
              ) : (
                <span className="glyph">♪</span>
              )}
              <span
                className="kill"
                role="button"
                tabIndex={-1}
                onClick={() => setAttachments((current) => current.filter((entry) => entry.key !== item.key))}
              >
                ×
              </span>
            </div>
          ))}
        </div>
      ) : null}

      {error ? <Alert>{error}</Alert> : null}

      <div className="bar">
        <div className="inline">
          <input
            ref={fileInput}
            type="file"
            multiple
            accept="image/*,video/*,audio/*"
            hidden
            onChange={(event) => void attach(event.target.files)}
          />
          <Button variant="ghost" small onClick={() => fileInput.current?.click()} disabled={busy}>
            ▤ Media
          </Button>
          {/* The composer handles a quick post; anything that needs trimming,
              a thumbnail or a description belongs in the studio. This is the
              desktop way in now that the top bar no longer carries one. */}
          <Link href="/create" className="button ghost small" style={{ whiteSpace: "nowrap" }}>
            ✦ Studio
          </Link>
          <select
            className="select"
            style={{ width: "auto", padding: "7px 10px", borderRadius: 10 }}
            value={visibility}
            onChange={(event) => setVisibility(event.target.value as Visibility)}
          >
            {VISIBILITIES.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
          {mode === "ANONYMOUS" ? (
            <span className="badge" data-tone="anon">
              anonymous
            </span>
          ) : null}
        </div>

        <div className="inline">
          <span
            className="muted"
            style={{ fontSize: "0.8rem", margin: 0, color: remaining < 100 ? "var(--danger)" : undefined }}
          >
            {remaining}
          </span>
          <Button onClick={() => void publish()} disabled={busy || (!text.trim() && attachments.length === 0)}>
            {busy ? "Posting…" : "Post"}
          </Button>
        </div>
      </div>
    </section>
  );
}
