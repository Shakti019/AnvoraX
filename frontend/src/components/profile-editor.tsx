"use client";

import { useState, type FormEvent } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import type { CreatorProfile } from "@/lib/types";
import { Alert, Button } from "./ui";

/**
 * Edit your own profile, in place on the profile page.
 *
 * <p>The header carried an "Edit profile" button that pointed at a /settings
 * route which does not exist. Rather than remove the affordance, the editing
 * surface is here: the fields the API actually accepts, saved in one request,
 * with the result folded straight back into the page so the header updates
 * without a reload.
 *
 * <p>Avatar and banner take URLs rather than a file picker because the upload
 * endpoint returns a storage key that the profile API does not accept — wiring
 * that properly is a separate change, and a text field that works beats a file
 * button that silently does nothing.
 */
export function ProfileEditor({
  profile,
  onSaved,
  onClose,
}: {
  profile: CreatorProfile;
  onSaved: (next: CreatorProfile) => void;
  onClose: () => void;
}) {
  const [displayName, setDisplayName] = useState(profile.displayName ?? "");
  const [bio, setBio] = useState(profile.bio ?? "");
  const [tagline, setTagline] = useState(profile.tagline ?? "");
  const [location, setLocation] = useState(profile.location ?? "");
  const [websiteUrl, setWebsiteUrl] = useState(profile.websiteUrl ?? "");
  const [avatarUrl, setAvatarUrl] = useState(profile.avatarUrl ?? "");
  const [bannerUrl, setBannerUrl] = useState(profile.bannerUrl ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // An empty string is "clear this field", but sending "" for a field the user
  // never filled in would blank it on every save. Only changed values go up.
  const changed = (next: string, before: string | null) => (next.trim() === (before ?? "") ? undefined : next.trim());

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      const body: Record<string, unknown> = {};
      const fields: [string, string, string | null][] = [
        ["displayName", displayName, profile.displayName],
        ["bio", bio, profile.bio],
        ["tagline", tagline, profile.tagline],
        ["location", location, profile.location],
        ["websiteUrl", websiteUrl, profile.websiteUrl],
        ["avatarUrl", avatarUrl, profile.avatarUrl],
        ["bannerUrl", bannerUrl, profile.bannerUrl],
      ];
      for (const [key, next, before] of fields) {
        const value = changed(next, before);
        if (value !== undefined) body[key] = value;
      }

      if (Object.keys(body).length === 0) {
        onClose();
        return;
      }

      const saved = await api.updateProfile(body);
      onSaved(saved);
      onClose();
    } catch (cause) {
      reportError("update profile", cause);
      setError(messageOf(cause, "Could not save. Check your connection."));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="panel profile-editor">
      <h3>Edit profile</h3>
      <form className="form" onSubmit={submit}>
        <label className="label">
          Display name
          <input className="field" maxLength={80} value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
        </label>

        <label className="label">
          Tagline
          <input
            className="field"
            maxLength={120}
            placeholder="One line under your name"
            value={tagline}
            onChange={(e) => setTagline(e.target.value)}
          />
        </label>

        <label className="label">
          Bio
          <textarea className="textarea" rows={3} maxLength={500} value={bio} onChange={(e) => setBio(e.target.value)} />
        </label>

        <div className="profile-editor-row">
          <label className="label">
            Location
            <input className="field" maxLength={80} value={location} onChange={(e) => setLocation(e.target.value)} />
          </label>
          <label className="label">
            Website
            <input
              className="field"
              type="url"
              placeholder="https://"
              value={websiteUrl}
              onChange={(e) => setWebsiteUrl(e.target.value)}
            />
          </label>
        </div>

        <div className="profile-editor-row">
          <label className="label">
            Avatar URL
            <input className="field" value={avatarUrl} onChange={(e) => setAvatarUrl(e.target.value)} />
          </label>
          <label className="label">
            Banner URL
            <input className="field" value={bannerUrl} onChange={(e) => setBannerUrl(e.target.value)} />
          </label>
        </div>

        {error ? <Alert>{error}</Alert> : null}

        <div className="profile-editor-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button type="submit" disabled={busy}>
            {busy ? "Saving…" : "Save changes"}
          </Button>
        </div>
      </form>
    </section>
  );
}
