/**
 * Client-side media helpers for the studio.
 *
 * Everything here runs in the browser against a `File` before it is uploaded,
 * so a 400 MB clip that would be rejected by the server never leaves the
 * machine, and an edited photo is re-encoded once rather than round-tripped.
 */
import { reportError } from "./errors";

export type MediaKind = "IMAGE" | "VIDEO" | "AUDIO" | "FILE";

export function kindOf(file: File): MediaKind {
  if (file.type.startsWith("image/")) return "IMAGE";
  if (file.type.startsWith("video/")) return "VIDEO";
  if (file.type.startsWith("audio/")) return "AUDIO";
  return "FILE";
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${(bytes / (1024 * 1024 * 1024)).toFixed(2)} GB`;
}

export function formatDuration(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) return "0:00";
  const total = Math.round(seconds);
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  return h > 0
    ? `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`
    : `${m}:${String(s).padStart(2, "0")}`;
}

/** Adjustments the studio's photo editor can apply. All are non-destructive until export. */
export type Edits = {
  rotate: 0 | 90 | 180 | 270;
  flipH: boolean;
  brightness: number;
  contrast: number;
  saturate: number;
  blur: number;
  filter: FilterName;
};

export type FilterName = "none" | "clarendon" | "gingham" | "moon" | "lark" | "warm" | "cool" | "vivid";

export const FILTERS: ReadonlyArray<readonly [FilterName, string]> = [
  ["none", "Original"],
  ["clarendon", "Clarendon"],
  ["gingham", "Gingham"],
  ["moon", "Moon"],
  ["lark", "Lark"],
  ["warm", "Warm"],
  ["cool", "Cool"],
  ["vivid", "Vivid"],
];

/** Preset multipliers layered on top of the manual sliders. */
const PRESETS: Record<FilterName, { brightness: number; contrast: number; saturate: number; sepia: number; hue: number }> = {
  none: { brightness: 1, contrast: 1, saturate: 1, sepia: 0, hue: 0 },
  clarendon: { brightness: 1.08, contrast: 1.2, saturate: 1.25, sepia: 0, hue: 0 },
  gingham: { brightness: 1.05, contrast: 0.9, saturate: 0.85, sepia: 0.12, hue: -8 },
  moon: { brightness: 1.05, contrast: 1.1, saturate: 0, sepia: 0, hue: 0 },
  lark: { brightness: 1.1, contrast: 0.95, saturate: 1.1, sepia: 0.05, hue: 4 },
  warm: { brightness: 1.02, contrast: 1.05, saturate: 1.2, sepia: 0.25, hue: -12 },
  cool: { brightness: 1.02, contrast: 1.05, saturate: 1.1, sepia: 0, hue: 18 },
  vivid: { brightness: 1.04, contrast: 1.25, saturate: 1.6, sepia: 0, hue: 0 },
};

export const DEFAULT_EDITS: Edits = {
  rotate: 0,
  flipH: false,
  brightness: 100,
  contrast: 100,
  saturate: 100,
  blur: 0,
  filter: "none",
};

export function isEdited(edits: Edits): boolean {
  return (
    edits.rotate !== 0 ||
    edits.flipH ||
    edits.brightness !== 100 ||
    edits.contrast !== 100 ||
    edits.saturate !== 100 ||
    edits.blur !== 0 ||
    edits.filter !== "none"
  );
}

/**
 * The same filter string drives the live `<img>` preview and the canvas export,
 * so what the user approves is exactly what gets uploaded.
 */
export function cssFilter(edits: Edits): string {
  const preset = PRESETS[edits.filter] ?? PRESETS.none;
  const brightness = (edits.brightness / 100) * preset.brightness;
  const contrast = (edits.contrast / 100) * preset.contrast;
  const saturate = (edits.saturate / 100) * preset.saturate;
  return [
    `brightness(${brightness.toFixed(3)})`,
    `contrast(${contrast.toFixed(3)})`,
    `saturate(${saturate.toFixed(3)})`,
    preset.sepia ? `sepia(${preset.sepia})` : "",
    preset.hue ? `hue-rotate(${preset.hue}deg)` : "",
    edits.blur ? `blur(${edits.blur}px)` : "",
  ]
    .filter(Boolean)
    .join(" ");
}

export function cssTransform(edits: Edits): string {
  return `rotate(${edits.rotate}deg) scaleX(${edits.flipH ? -1 : 1})`;
}

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error("Could not read that image"));
    image.src = src;
  });
}

/**
 * Bakes the edits into a new JPEG/PNG. Rotation swaps the canvas dimensions so a
 * portrait shot turned sideways is not cropped to the original landscape box.
 */
export async function renderEdits(file: File, edits: Edits): Promise<File> {
  const url = URL.createObjectURL(file);
  try {
    const image = await loadImage(url);
    const swapped = edits.rotate === 90 || edits.rotate === 270;
    const canvas = document.createElement("canvas");
    canvas.width = swapped ? image.naturalHeight : image.naturalWidth;
    canvas.height = swapped ? image.naturalWidth : image.naturalHeight;

    const context = canvas.getContext("2d");
    if (!context) return file;

    context.filter = cssFilter(edits);
    context.translate(canvas.width / 2, canvas.height / 2);
    context.rotate((edits.rotate * Math.PI) / 180);
    if (edits.flipH) context.scale(-1, 1);
    context.drawImage(image, -image.naturalWidth / 2, -image.naturalHeight / 2);

    const type = file.type === "image/png" ? "image/png" : "image/jpeg";
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, type, 0.92));
    if (!blob) return file;

    const name = file.name.replace(/\.[^.]+$/, "") + (type === "image/png" ? ".png" : ".jpg");
    return new File([blob], name, { type });
  } catch (cause) {
    // An unreadable image is the server's problem to report, not a reason to
    // silently drop the user's file — but a canvas that cannot render it is
    // also why the uploaded photo will not carry the edits.
    reportError("render image edits", cause);
    return file;
  } finally {
    URL.revokeObjectURL(url);
  }
}

export type VideoProbe = { duration: number; width: number; height: number; thumbnail: File | null };

/**
 * Reads a clip's duration and grabs a frame for the thumbnail. YouTube picks a
 * frame for you too; seeking a little way in avoids the black opening frame.
 */
export function probeVideo(file: File, atSecond = 1): Promise<VideoProbe> {
  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const video = document.createElement("video");
    const fail = () => {
      URL.revokeObjectURL(url);
      resolve({ duration: 0, width: 0, height: 0, thumbnail: null });
    };

    video.preload = "metadata";
    video.muted = true;
    video.playsInline = true;
    video.src = url;

    video.onerror = fail;
    video.onloadedmetadata = () => {
      const duration = Number.isFinite(video.duration) ? video.duration : 0;
      video.currentTime = Math.min(atSecond, Math.max(0, duration - 0.1));
    };
    video.onseeked = () => {
      const canvas = document.createElement("canvas");
      canvas.width = video.videoWidth;
      canvas.height = video.videoHeight;
      const context = canvas.getContext("2d");
      if (!context || !canvas.width) {
        URL.revokeObjectURL(url);
        resolve({ duration: video.duration || 0, width: 0, height: 0, thumbnail: null });
        return;
      }
      context.drawImage(video, 0, 0, canvas.width, canvas.height);
      canvas.toBlob((blob) => {
        URL.revokeObjectURL(url);
        resolve({
          duration: video.duration || 0,
          width: canvas.width,
          height: canvas.height,
          thumbnail: blob ? new File([blob], "thumbnail.jpg", { type: "image/jpeg" }) : null,
        });
      }, "image/jpeg", 0.85);
    };
  });
}
