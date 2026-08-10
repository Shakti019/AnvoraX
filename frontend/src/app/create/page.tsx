"use client";

import { useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Shell } from "@/components/shell";
import { Alert, Avatar, Button } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import {
  DEFAULT_EDITS,
  FILTERS,
  cssFilter,
  cssTransform,
  formatBytes,
  formatDuration,
  isEdited,
  kindOf,
  probeVideo,
  renderEdits,
  type Edits,
} from "@/lib/media";
import { useSession } from "@/lib/session";
import type { UploadLimits, Visibility } from "@/lib/types";

type Kind = "POST" | "PHOTO" | "VIDEO" | "SHORT" | "STORY";

const KINDS: ReadonlyArray<{ id: Kind; label: string; icon: string; blurb: string }> = [
  { id: "POST", label: "Post", icon: "✎", blurb: "Text-first, up to 5000 characters" },
  { id: "PHOTO", label: "Photo", icon: "◧", blurb: "One image or a carousel, with filters" },
  { id: "VIDEO", label: "Video", icon: "▶", blurb: "Long-form, with title and description" },
  { id: "SHORT", label: "Short", icon: "⚡", blurb: "Vertical clip under 60 seconds" },
  { id: "STORY", label: "Story", icon: "◍", blurb: "Disappears after 24 hours" },
];

const VISIBILITIES: ReadonlyArray<readonly [Visibility, string]> = [
  ["PUBLIC", "Everyone"],
  ["FOLLOWERS", "Followers"],
  ["UNLISTED", "Unlisted"],
  ["PRIVATE", "Only me"],
];

const STORY_COLORS = ["#1d6ff2", "#f4471f", "#0f9d58", "#7c3aed", "#0f1722", "#ff8a1f"];

const ACCEPT: Record<Kind, string> = {
  POST: "image/*,video/*",
  PHOTO: "image/*",
  VIDEO: "video/*",
  SHORT: "video/*",
  STORY: "image/*,video/*",
};

/** One staged file plus whatever the editor has done to it so far. */
type Draft = {
  id: string;
  file: File;
  url: string;
  kind: "IMAGE" | "VIDEO" | "AUDIO" | "FILE";
  edits: Edits;
  duration: number;
  thumbnail: File | null;
};

let seq = 0;

export default function CreatePage() {
  const router = useRouter();
  const { me, mode } = useSession();
  const fileInput = useRef<HTMLInputElement>(null);

  const [kind, setKind] = useState<Kind>("POST");
  const [drafts, setDrafts] = useState<Draft[]>([]);
  const [selected, setSelected] = useState(0);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [tags, setTags] = useState("");
  const [visibility, setVisibility] = useState<Visibility>("PUBLIC");
  const [background, setBackground] = useState(STORY_COLORS[0]);
  const [commentsEnabled, setCommentsEnabled] = useState(true);
  const [allowRemix, setAllowRemix] = useState(true);
  const [closeFriendsOnly, setCloseFriendsOnly] = useState(false);

  const [limits, setLimits] = useState<UploadLimits | null>(null);
  const [dragging, setDragging] = useState(false);
  const [busy, setBusy] = useState(false);
  const [progress, setProgress] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<string | null>(null);

  useEffect(() => {
    api.uploadLimits().then(setLimits).catch((cause) => reportError("upload limits", cause));
  }, []);

  // Object URLs are a finite resource; release them when the draft goes away.
  useEffect(() => {
    return () => drafts.forEach((draft) => URL.revokeObjectURL(draft.url));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const limitFor = useCallback(
    (fileKind: string) => {
      if (!limits) return Number.POSITIVE_INFINITY;
      if (fileKind === "IMAGE") return limits.image;
      if (fileKind === "VIDEO") return limits.video;
      if (fileKind === "AUDIO") return limits.audio;
      return limits.file;
    },
    [limits],
  );

  const single = kind === "VIDEO" || kind === "SHORT" || kind === "STORY";

  const accept = useCallback(
    async (files: FileList | File[] | null) => {
      const incoming = Array.from(files ?? []);
      if (incoming.length === 0) return;
      setError(null);

      const staged: Draft[] = [];
      for (const file of incoming) {
        const fileKind = kindOf(file);
        const limit = limitFor(fileKind);
        if (file.size > limit) {
          setError(
            `${file.name} is ${formatBytes(file.size)} — ${fileKind.toLowerCase()} uploads are capped at ${formatBytes(limit)}.`,
          );
          continue;
        }
        if ((kind === "PHOTO" && fileKind !== "IMAGE") || ((kind === "VIDEO" || kind === "SHORT") && fileKind !== "VIDEO")) {
          setError(`${file.name} is not a ${kind === "PHOTO" ? "photo" : "video"}.`);
          continue;
        }

        const draft: Draft = {
          id: `d${(seq += 1)}`,
          file,
          url: URL.createObjectURL(file),
          kind: fileKind,
          edits: { ...DEFAULT_EDITS },
          duration: 0,
          thumbnail: null,
        };
        if (fileKind === "VIDEO") {
          const probe = await probeVideo(file);
          draft.duration = probe.duration;
          draft.thumbnail = probe.thumbnail;
          if (kind === "SHORT" && probe.duration > 60) {
            setError(`${file.name} runs ${formatDuration(probe.duration)} — a short has to be 60 seconds or less.`);
            URL.revokeObjectURL(draft.url);
            continue;
          }
        }
        staged.push(draft);
        if (single) break;
      }

      if (staged.length === 0) return;
      setDrafts((current) => {
        if (single) {
          current.forEach((draft) => URL.revokeObjectURL(draft.url));
          return staged.slice(0, 1);
        }
        return [...current, ...staged].slice(0, 10);
      });
      setSelected(0);
    },
    [kind, limitFor, single],
  );

  const patchEdits = (patch: Partial<Edits>) =>
    setDrafts((current) =>
      current.map((draft, index) => (index === selected ? { ...draft, edits: { ...draft.edits, ...patch } } : draft)),
    );

  const removeDraft = (id: string) =>
    setDrafts((current) => {
      const gone = current.find((draft) => draft.id === id);
      if (gone) URL.revokeObjectURL(gone.url);
      const next = current.filter((draft) => draft.id !== id);
      setSelected((index) => Math.max(0, Math.min(index, next.length - 1)));
      return next;
    });

  const reset = () => {
    drafts.forEach((draft) => URL.revokeObjectURL(draft.url));
    setDrafts([]);
    setTitle("");
    setDescription("");
    setTags("");
    setSelected(0);
  };

  /** Uploads every staged file, baking photo edits in first, and returns the keys. */
  const uploadAll = async (folder: string) => {
    const keys: string[] = [];
    for (let index = 0; index < drafts.length; index += 1) {
      const draft = drafts[index];
      setProgress(`Uploading ${index + 1} of ${drafts.length}…`);
      const payload =
        draft.kind === "IMAGE" && isEdited(draft.edits) ? await renderEdits(draft.file, draft.edits) : draft.file;
      const uploaded = await api.upload(payload, folder);
      keys.push(uploaded.key);
    }
    return keys;
  };

  const hashtagText = useMemo(() => {
    const cleaned = tags
      .split(/[\s,]+/)
      .map((tag) => tag.replace(/^#/, "").trim())
      .filter(Boolean);
    return cleaned.length ? cleaned.map((tag) => `#${tag}`).join(" ") : "";
  }, [tags]);

  const tagList = useMemo(
    () =>
      tags
        .split(/[\s,]+/)
        .map((tag) => tag.replace(/^#/, "").trim())
        .filter(Boolean),
    [tags],
  );

  const canPublish = (() => {
    if (busy) return false;
    if (kind === "POST") return Boolean(description.trim()) || drafts.length > 0;
    if (kind === "PHOTO") return drafts.length > 0;
    if (kind === "VIDEO") return drafts.length > 0 && Boolean(title.trim());
    if (kind === "SHORT") return drafts.length > 0;
    return drafts.length > 0 || Boolean(description.trim());
  })();

  const publish = async () => {
    if (!canPublish) return;
    setBusy(true);
    setError(null);
    setDone(null);
    try {
      if (kind === "POST" || kind === "PHOTO") {
        const keys = await uploadAll("posts");
        setProgress("Publishing…");
        // Hashtags are parsed out of the body server-side, so they ride along
        // with the description rather than travelling as a separate field.
        const body = [description.trim(), hashtagText].filter(Boolean).join("\n\n");
        const post = await api.createPost({
          title: title.trim() || undefined,
          text: body || undefined,
          mediaKeys: keys.length ? keys : undefined,
          visibility,
        });
        setDone(post.id);
        reset();
        router.push("/home");
        return;
      }

      const draft = drafts[0];
      const [mediaKey] = await uploadAll(kind === "STORY" ? "stories" : kind === "SHORT" ? "shorts" : "videos");
      let thumbnailKey: string | undefined;
      if (draft?.thumbnail) {
        setProgress("Uploading thumbnail…");
        thumbnailKey = (await api.upload(draft.thumbnail, "thumbnails")).key;
      }

      setProgress("Publishing…");
      if (kind === "VIDEO") {
        await api.createVideo({
          title: title.trim(),
          description: description.trim() || undefined,
          videoKey: mediaKey,
          thumbnailKey,
          duration: Math.round(draft?.duration ?? 0),
          sizeBytes: draft?.file.size,
          tags: tagList,
          visibility,
          commentsEnabled,
        });
        router.push("/home?lens=videos");
      } else if (kind === "SHORT") {
        await api.createShort({
          caption: [description.trim(), hashtagText].filter(Boolean).join(" ") || undefined,
          videoKey: mediaKey,
          thumbnailKey,
          duration: Math.round(draft?.duration ?? 0),
          sizeBytes: draft?.file.size,
          visibility,
          allowRemix,
          commentsEnabled,
        });
        router.push("/shorts");
      } else {
        await api.createStory({
          caption: description.trim() || undefined,
          mediaKey: mediaKey ?? undefined,
          backgroundColor: drafts.length === 0 ? background : undefined,
          visibility,
          closeFriendsOnly,
        });
        router.push("/home");
      }
      reset();
    } catch (cause) {
      reportError("publish", cause);
      setError(messageOf(cause, "Could not publish — please try again."));
    } finally {
      setBusy(false);
      setProgress(null);
    }
  };

  const current = drafts[selected];
  const showEditor = current?.kind === "IMAGE";

  return (
    <Shell className="creator-shell" title="" width="feed">
      <div className="studio">
        <nav className="studio-kinds">
          {KINDS.map((option) => (
            <button
              key={option.id}
              type="button"
              data-active={kind === option.id}
              onClick={() => {
                setKind(option.id);
                setError(null);
              }}
            >
              <span className="glyph">{option.icon}</span>
              <span className="label">{option.label}</span>
              <span className="blurb">{option.blurb}</span>
            </button>
          ))}
        </nav>

        <div className="studio-grid">
          <section className="panel studio-stage">
            <div
              className="dropzone"
              data-dragging={dragging}
              data-filled={drafts.length > 0}
              onDragOver={(event) => {
                event.preventDefault();
                setDragging(true);
              }}
              onDragLeave={() => setDragging(false)}
              onDrop={(event) => {
                event.preventDefault();
                setDragging(false);
                void accept(event.dataTransfer.files);
              }}
            >
              {current ? (
                <div className="stage-frame" data-vertical={kind === "SHORT" || kind === "STORY"}>
                  {current.kind === "IMAGE" ? (
                    // eslint-disable-next-line @next/next/no-img-element
                    <img
                      src={current.url}
                      alt=""
                      style={{ filter: cssFilter(current.edits), transform: cssTransform(current.edits) }}
                    />
                  ) : (
                    <video src={current.url} controls playsInline />
                  )}
                </div>
              ) : kind === "STORY" ? (
                <div className="stage-frame" data-vertical="true" style={{ background }}>
                  <p className="story-text">{description || "Type something, or drop a photo"}</p>
                </div>
              ) : (
                <div className="dropzone-empty">
                  <span className="glyph">⬆</span>
                  <strong>Drag {single ? "a file" : "files"} here</strong>
                  <p className="muted">
                    {kind === "VIDEO"
                      ? `MP4, WebM or MOV up to ${limits ? formatBytes(limits.video) : "500 MB"}`
                      : kind === "SHORT"
                        ? "Vertical clip, 60 seconds or less"
                        : `JPG, PNG, GIF or WebP up to ${limits ? formatBytes(limits.image) : "15 MB"}`}
                  </p>
                  <Button variant="secondary" small onClick={() => fileInput.current?.click()}>
                    Choose from device
                  </Button>
                </div>
              )}

              <input
                ref={fileInput}
                type="file"
                hidden
                multiple={!single}
                accept={ACCEPT[kind]}
                onChange={(event) => {
                  void accept(event.target.files);
                  if (fileInput.current) fileInput.current.value = "";
                }}
              />
            </div>

            {drafts.length > 0 ? (
              <div className="filmstrip">
                {drafts.map((draft, index) => (
                  <button
                    key={draft.id}
                    type="button"
                    className="frame"
                    data-active={index === selected}
                    onClick={() => setSelected(index)}
                  >
                    {draft.kind === "IMAGE" ? (
                      // eslint-disable-next-line @next/next/no-img-element
                      <img src={draft.url} alt="" style={{ filter: cssFilter(draft.edits) }} />
                    ) : (
                      <span className="glyph">▶</span>
                    )}
                    <span
                      className="kill"
                      role="button"
                      tabIndex={-1}
                      onClick={(event) => {
                        event.stopPropagation();
                        removeDraft(draft.id);
                      }}
                    >
                      ×
                    </span>
                  </button>
                ))}
                {!single ? (
                  <button type="button" className="frame add" onClick={() => fileInput.current?.click()}>
                    +
                  </button>
                ) : null}
              </div>
            ) : null}

            {current ? (
              <p className="muted stage-meta">
                {current.file.name} · {formatBytes(current.file.size)}
                {current.kind === "VIDEO" && current.duration ? ` · ${formatDuration(current.duration)}` : ""}
                {current.thumbnail ? " · thumbnail captured" : ""}
              </p>
            ) : null}

            {showEditor ? (
              <div className="editor">
                <div className="editor-row">
                  <Button variant="ghost" small onClick={() => patchEdits({ rotate: ((current.edits.rotate + 90) % 360) as Edits["rotate"] })}>
                    ⟳ Rotate
                  </Button>
                  <Button variant="ghost" small onClick={() => patchEdits({ flipH: !current.edits.flipH })}>
                    ⇋ Flip
                  </Button>
                  <Button variant="ghost" small onClick={() => patchEdits({ ...DEFAULT_EDITS })}>
                    ↺ Reset
                  </Button>
                </div>

                <div className="filter-row">
                  {FILTERS.map(([name, label]) => (
                    <button
                      key={name}
                      type="button"
                      className="filter-chip"
                      data-active={current.edits.filter === name}
                      onClick={() => patchEdits({ filter: name })}
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img src={current.url} alt="" style={{ filter: cssFilter({ ...DEFAULT_EDITS, filter: name }) }} />
                      <span>{label}</span>
                    </button>
                  ))}
                </div>

                <div className="slider-grid">
                  {(
                    [
                      ["brightness", "Brightness", 20, 200],
                      ["contrast", "Contrast", 20, 200],
                      ["saturate", "Saturation", 0, 250],
                      ["blur", "Blur", 0, 10],
                    ] as const
                  ).map(([key, label, min, max]) => (
                    <label key={key} className="slider">
                      <span>
                        {label}
                        <em>{current.edits[key]}</em>
                      </span>
                      <input
                        type="range"
                        min={min}
                        max={max}
                        value={current.edits[key]}
                        onChange={(event) => patchEdits({ [key]: Number(event.target.value) } as Partial<Edits>)}
                      />
                    </label>
                  ))}
                </div>
              </div>
            ) : null}
          </section>

          <section className="panel studio-form">
            <div className="inline" style={{ gap: 10 }}>
              <Avatar name={me?.handle} url={me?.avatarUrl} anonymous={mode === "ANONYMOUS"} size={38} />
              <div>
                <strong>{me?.displayName ?? me?.handle}</strong>
                <div className="meta">
                  Publishing as @{me?.handle}
                  {mode === "ANONYMOUS" ? " · anonymous" : ""}
                </div>
              </div>
            </div>

            {kind === "VIDEO" || kind === "POST" || kind === "PHOTO" ? (
              <label className="field-label">
                Title {kind === "VIDEO" ? <em>required</em> : <em>optional</em>}
                <input
                  className="field"
                  maxLength={150}
                  placeholder={kind === "VIDEO" ? "A title that earns the click" : "Give it a headline"}
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                />
              </label>
            ) : null}

            <label className="field-label">
              {kind === "VIDEO" ? "Description" : kind === "STORY" ? "Caption" : "Body"}
              <textarea
                className="textarea"
                rows={kind === "VIDEO" || kind === "POST" ? 7 : 4}
                maxLength={kind === "SHORT" ? 300 : kind === "STORY" ? 500 : 5000}
                placeholder={
                  kind === "VIDEO"
                    ? "Tell viewers what this is about. Links and timestamps welcome."
                    : mode === "ANONYMOUS"
                      ? `Post anonymously as ${me?.handle}…`
                      : "What's happening?"
                }
                value={description}
                onChange={(event) => setDescription(event.target.value)}
              />
            </label>

            {kind !== "STORY" ? (
              <label className="field-label">
                Hashtags
                <input
                  className="field"
                  placeholder="design, buildinpublic, anvorax"
                  value={tags}
                  onChange={(event) => setTags(event.target.value)}
                />
                {hashtagText ? <span className="hint">{hashtagText}</span> : null}
              </label>
            ) : null}

            {kind === "STORY" && drafts.length === 0 ? (
              <div className="field-label">
                Background
                <div className="swatches">
                  {STORY_COLORS.map((color) => (
                    <button
                      key={color}
                      type="button"
                      style={{ background: color }}
                      data-active={background === color}
                      onClick={() => setBackground(color)}
                    />
                  ))}
                </div>
              </div>
            ) : null}

            <label className="field-label">
              Who can see this
              <select
                className="select"
                value={visibility}
                onChange={(event) => setVisibility(event.target.value as Visibility)}
              >
                {VISIBILITIES.map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            </label>

            <div className="toggles">
              {kind === "VIDEO" || kind === "SHORT" ? (
                <label className="toggle">
                  <input
                    type="checkbox"
                    checked={commentsEnabled}
                    onChange={(event) => setCommentsEnabled(event.target.checked)}
                  />
                  Allow comments
                </label>
              ) : null}
              {kind === "SHORT" ? (
                <label className="toggle">
                  <input type="checkbox" checked={allowRemix} onChange={(event) => setAllowRemix(event.target.checked)} />
                  Allow remixes
                </label>
              ) : null}
              {kind === "STORY" ? (
                <label className="toggle">
                  <input
                    type="checkbox"
                    checked={closeFriendsOnly}
                    onChange={(event) => setCloseFriendsOnly(event.target.checked)}
                  />
                  Close friends only
                </label>
              ) : null}
            </div>

            {error ? <Alert>{error}</Alert> : null}
            {done ? <p className="hint">Published.</p> : null}

            <div className="studio-actions">
              <Button variant="ghost" onClick={reset} disabled={busy}>
                Discard
              </Button>
              <Button variant="flame" onClick={() => void publish()} disabled={!canPublish}>
                {busy ? (progress ?? "Publishing…") : `Publish ${KINDS.find((k) => k.id === kind)?.label.toLowerCase()}`}
              </Button>
            </div>

            {limits ? (
              <p className="muted" style={{ fontSize: "0.75rem" }}>
                Limits — photos {formatBytes(limits.image)}, video {formatBytes(limits.video)}, audio{" "}
                {formatBytes(limits.audio)}.
              </p>
            ) : null}
          </section>
        </div>
      </div>
    </Shell>
  );
}
