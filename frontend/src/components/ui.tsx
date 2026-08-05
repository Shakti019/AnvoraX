"use client";

import type { ButtonHTMLAttributes, ReactNode } from "react";
import { hueOf, initials } from "@/lib/format";
import type { AuthorView } from "@/lib/types";

export function Avatar({
  name,
  url,
  anonymous = false,
  size = 40,
}: {
  name: string | null | undefined;
  url?: string | null;
  anonymous?: boolean;
  size?: number;
}) {
  const hue = hueOf(name);
  // Public avatars roam the whole wheel; anonymous ones are pinned to the
  // red→orange band so the mode reads at a glance, shape and colour together.
  const warm = 8 + (hue % 30);
  return (
    <div
      className="avatar"
      data-anon={anonymous}
      style={{
        width: size,
        height: size,
        fontSize: size * 0.36,
        backgroundImage: url ? `url(${url})` : undefined,
        background: url
          ? undefined
          : anonymous
            ? `linear-gradient(135deg, hsl(${warm} 88% 55%), hsl(${warm + 22} 95% 56%))`
            : `linear-gradient(135deg, hsl(${hue} 72% 58%), hsl(${(hue + 45) % 360} 76% 48%))`,
      }}
      title={name ?? undefined}
    >
      {!url && initials(name)}
    </div>
  );
}

export function AuthorChip({ author, size = 40 }: { author: AuthorView | null; size?: number }) {
  if (!author) return <Avatar name="?" size={size} />;
  return <Avatar name={author.handle} url={author.avatarUrl} anonymous={author.anonymous} size={size} />;
}

export function Button({
  variant = "primary",
  small,
  children,
  ...rest
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: "primary" | "secondary" | "ghost" | "danger" | "flame"; small?: boolean }) {
  const classes = ["button"];
  if (variant !== "primary") classes.push(variant);
  if (small) classes.push("small");
  return (
    <button type="button" {...rest} className={`${classes.join(" ")} ${rest.className ?? ""}`.trim()}>
      {children}
    </button>
  );
}

export function Empty({ glyph = "✦", title, hint }: { glyph?: string; title: string; hint?: string }) {
  return (
    <div className="empty">
      <span className="glyph">{glyph}</span>
      <strong>{title}</strong>
      {hint ? <p className="muted">{hint}</p> : null}
    </div>
  );
}

export function Loading({ rows = 3 }: { rows?: number }) {
  return (
    <div className="list">
      {Array.from({ length: rows }, (_, index) => (
        <div key={index} className="skeleton" />
      ))}
    </div>
  );
}

export function Alert({ children, tone = "error" }: { children: ReactNode; tone?: "error" | "ok" }) {
  return (
    <div className="alert" data-tone={tone === "ok" ? "ok" : undefined}>
      {children}
    </div>
  );
}

export function Tabs<T extends string>({
  value,
  options,
  onChange,
}: {
  value: T;
  options: ReadonlyArray<readonly [T, string]>;
  onChange: (next: T) => void;
}) {
  return (
    <div className="tabs">
      {options.map(([key, label]) => (
        <button key={key} type="button" data-active={value === key} onClick={() => onChange(key)}>
          {label}
        </button>
      ))}
    </div>
  );
}

export function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="stat">
      <span className="muted">{label}</span>
      <strong>{value}</strong>
    </div>
  );
}
