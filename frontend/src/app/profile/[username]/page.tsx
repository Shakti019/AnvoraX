"use client";

import { useParams, useSearchParams } from "next/navigation";
import { Suspense, useCallback, useEffect, useState } from "react";
import { AnalyticsPanel } from "@/components/analytics-panel";
import { CelebrityMark } from "@/components/celebrity";
import { DeleteButton } from "@/components/owner-actions";
import { PostCard } from "@/components/post-card";
import { ProfileEditor } from "@/components/profile-editor";
import { SavedPanel } from "@/components/saved-panel";
import { Shell } from "@/components/shell";
import { Avatar, Button, Empty, Loading, Stat, Tabs } from "@/components/ui";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { compact } from "@/lib/format";
import { useSession } from "@/lib/session";
import type { CreatorProfile, FollowUser, PostResponse, ShortResponse, VideoResponse } from "@/lib/types";

type Tab = "posts" | "photos" | "videos" | "shorts" | "followers" | "saved" | "analytics";

function ProfileBody() {
  const params = useParams<{ username: string }>();
  const search = useSearchParams();
  const username = decodeURIComponent(params.username);
  const { me } = useSession();

  const [profile, setProfile] = useState<CreatorProfile | null>(null);
  const [tab, setTab] = useState<Tab>("posts");
  const [posts, setPosts] = useState<PostResponse[]>([]);
  const [videos, setVideos] = useState<VideoResponse[]>([]);
  const [shorts, setShorts] = useState<ShortResponse[]>([]);
  const [followers, setFollowers] = useState<FollowUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    api
      .profile(username)
      .then(setProfile)
      .catch((cause) => {
        // A 404 really is "no such creator"; anything else is our failure and
        // must not be reported as the profile not existing.
        reportError("profile", cause);
        setError(messageOf(cause, "No such creator"));
      })
      .finally(() => setLoading(false));
  }, [username]);

  const loadTab = useCallback(
    (which: Tab) => {
      const failed = (what: string) => (cause: unknown) => {
        reportError(`profile ${what}`, cause);
        setError(messageOf(cause, `Could not load ${what}.`));
      };
      if (which === "posts" || which === "photos")
        api.postsBy(username).then((r) => setPosts(r.content)).catch(failed("posts"));
      if (which === "videos") api.videosBy(username).then((r) => setVideos(r.content)).catch(failed("videos"));
      if (which === "shorts")
        api
          .shortsFollowing()
          .then((r) => setShorts(r.content.filter((clip) => clip.author?.handle === username)))
          .catch(failed("shorts"));
      if (which === "followers")
        api.followers(username).then((r) => setFollowers(r.content)).catch(failed("followers"));
    },
    [username],
  );

  useEffect(() => loadTab(tab), [tab, loadTab]);

  // ?tab=saved / ?tab=analytics is how the account menu and the old /bookmarks
  // and /analytics routes land on the right section of your own profile.
  const isMe = me?.username === username;
  useEffect(() => {
    const wanted = search.get("tab");
    if ((wanted === "saved" || wanted === "analytics") && isMe) setTab(wanted);
  }, [search, isMe]);

  const toggleFollow = async () => {
    if (!profile || busy) return;
    setBusy(true);
    try {
      const state = profile.followedByViewer ? await api.unfollow(username) : await api.follow(username);
      setProfile({ ...profile, followedByViewer: state.following, followerCount: state.followerCount });
    } finally {
      setBusy(false);
    }
  };

  const toggleSubscribe = async () => {
    if (!profile || busy) return;
    setBusy(true);
    try {
      const state = profile.subscribedByViewer ? await api.unsubscribe(username) : await api.subscribe(username);
      setProfile({ ...profile, subscribedByViewer: state.subscribed, followedByViewer: state.following });
    } finally {
      setBusy(false);
    }
  };

  if (loading) {
    return (
      <Shell title="Profile">
        <Loading rows={4} />
      </Shell>
    );
  }

  if (!profile) {
    return (
      <Shell title="Profile">
        <div className="panel">
          <Empty glyph="⚑" title={error ?? "Not found"} hint={`No creator named @${username}.`} />
        </div>
      </Shell>
    );
  }

  // The whole header restyles when the crown is held — gold rim, gradient
  // banner, crowned avatar. It is dynamic by construction: the flag comes from
  // the same 24-hour score the spotlight uses, so the theme leaves with the
  // crown without anyone touching this page.
  const crowned = profile.celebrity?.reigning === true;

  return (
    <Shell title="">
      {/* The header is one continuous surface — cover, avatar, identity, stats —
          rather than a stack of separate bordered boxes. On a phone it collapses
          to a single centred column instead of overflowing sideways. */}
      <section className="profile-hero" data-celebrity={crowned}>
        <div
          className="profile-cover"
          style={profile.bannerUrl ? { backgroundImage: `url(${profile.bannerUrl})` } : undefined}
        >
          {crowned ? (
            <span className="profile-crown-ribbon">
              ♛ Celebrity of AnvoraX
              {profile.celebrity.reason ? <em>{profile.celebrity.reason}</em> : null}
              <b>{compact(Math.round(profile.celebrity.score))} pts</b>
            </span>
          ) : null}
        </div>

        <div className="profile-identity">
          <span className="profile-avatar celeb-avatar" data-size={crowned ? "profile" : undefined}>
            <Avatar name={profile.username} url={profile.avatarUrl} size={112} />
            {crowned ? <span className="celeb-crown-badge">♛</span> : null}
          </span>

          <div className="profile-name-block">
            <h2>
              {profile.displayName ?? profile.username}
              <CelebrityMark badge={profile.celebrity} size="large" />
            </h2>
            <p className="profile-handle">@{profile.username}</p>
            {profile.bio ? <p className="profile-bio">{profile.bio}</p> : null}
            {profile.location || profile.websiteUrl ? (
              <div className="profile-links">
                {profile.location ? <span className="chip">◉ {profile.location}</span> : null}
                {profile.websiteUrl ? (
                  <a className="chip" href={profile.websiteUrl} target="_blank" rel="noreferrer">
                    ↗ {profile.websiteUrl.replace(/^https?:\/\//, "")}
                  </a>
                ) : null}
              </div>
            ) : null}
          </div>

          <div className="profile-cta">
            {isMe ? (
              <Button variant="secondary" onClick={() => setEditing((on) => !on)}>
                {editing ? "Close editor" : "Edit profile"}
              </Button>
            ) : (
              <>
                <Button
                  variant={profile.followedByViewer ? "secondary" : "primary"}
                  onClick={() => void toggleFollow()}
                  disabled={busy}
                >
                  {profile.followedByViewer ? "Following" : "Follow"}
                </Button>
                <Button
                  variant={profile.subscribedByViewer ? "secondary" : "ghost"}
                  onClick={() => void toggleSubscribe()}
                  disabled={busy}
                >
                  {profile.subscribedByViewer ? "Subscribed" : "Subscribe"}
                </Button>
              </>
            )}
          </div>
        </div>

        <div className="profile-stats">
          <Stat label="Followers" value={compact(profile.followerCount)} />
          <Stat label="Following" value={compact(profile.followingCount)} />
          <Stat label="Subscribers" value={compact(profile.subscriberCount)} />
          <Stat label="Total views" value={compact(profile.totalViews)} />
          {profile.celebrity?.rank != null ? (
            <Stat label="Today's rank" value={`#${profile.celebrity.rank}`} />
          ) : null}
        </div>
      </section>

      {editing && isMe ? (
        <ProfileEditor profile={profile} onSaved={setProfile} onClose={() => setEditing(false)} />
      ) : null}

      <Tabs
        value={tab}
        options={
          // Saved and Analytics are private account surfaces, so they only
          // appear on your own profile — never on somebody else's.
          isMe
            ? ([
                ["posts", "Posts"],
                ["photos", "Photos"],
                ["videos", "Videos"],
                ["shorts", "Shorts"],
                ["followers", "Followers"],
                ["saved", "Saved"],
                ["analytics", "Analytics"],
              ] as const)
            : ([
                ["posts", "Posts"],
                ["photos", "Photos"],
                ["videos", "Videos"],
                ["shorts", "Shorts"],
                ["followers", "Followers"],
              ] as const)
        }
        onChange={setTab}
      />

      {tab === "saved" && isMe ? <SavedPanel /> : null}
      {tab === "analytics" && isMe ? <AnalyticsPanel /> : null}

      {tab === "posts" ? (
        <div className="list">
          {posts.map((post) => (
            <PostCard key={post.id} post={post} onRemoved={(id) => setPosts((p) => p.filter((x) => x.id !== id))} />
          ))}
          {posts.length === 0 ? (
            <div className="panel">
              <Empty title="No posts yet" />
            </div>
          ) : null}
        </div>
      ) : null}

      {tab === "photos" ? (
        (() => {
          // One cell per media item, newest first — the grid a visitor scans
          // before they read a single caption.
          const cells = posts.flatMap((post) =>
            post.media.filter((item) => item.url).map((item) => ({ post, item })),
          );
          return cells.length > 0 ? (
            <div className="photo-grid">
              {cells.map(({ post, item }) => (
                <div key={`${post.id}:${item.key}`} className="photo-cell" title={post.title ?? post.text ?? ""}>
                  {item.kind === "VIDEO" ? (
                    <>
                      <video src={item.url ?? ""} muted preload="metadata" />
                      <span className="corner">▶</span>
                    </>
                  ) : (
                    <>
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img src={item.url ?? ""} alt="" loading="lazy" />
                      {post.media.length > 1 ? <span className="corner">❏</span> : null}
                    </>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <div className="panel">
              <Empty glyph="◧" title="No photos yet" hint="Posts with images and clips show up here." />
            </div>
          );
        })()
      ) : null}

      {tab === "videos" ? (
        <div className="media-grid">
          {videos.map((video) => (
            <div key={video.id} className="video-card">
              <div className="thumb">
                {video.thumbnailUrl ? (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={video.thumbnailUrl} alt="" loading="lazy" />
                ) : (
                  <span>▶</span>
                )}
                {video.own ? (
                  <span className="tile-owner">
                    <DeleteButton
                      kind="video"
                      id={video.id}
                      compact
                      onDeleted={(id) => setVideos((current) => current.filter((item) => item.id !== id))}
                    />
                  </span>
                ) : null}
              </div>
              <div className="row">
                <div className="meta-block">
                  <h3>{video.title}</h3>
                  <span className="sub">{compact(video.viewCount)} views</span>
                </div>
              </div>
            </div>
          ))}
          {videos.length === 0 ? (
            <div className="panel">
              <Empty title="No videos yet" />
            </div>
          ) : null}
        </div>
      ) : null}

      {tab === "shorts" ? (
        <div className="shorts-rail">
          {shorts.map((clip) => (
            <div key={clip.id} className="short-tile">
              {clip.thumbnailUrl ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img src={clip.thumbnailUrl} alt="" />
              ) : null}
              <div className="overlay">{clip.caption}</div>
              {clip.own ? (
                <span className="tile-owner">
                  <DeleteButton
                    kind="short"
                    id={clip.id}
                    compact
                    onDeleted={(id) => setShorts((current) => current.filter((item) => item.id !== id))}
                  />
                </span>
              ) : null}
            </div>
          ))}
          {shorts.length === 0 ? (
            <div className="panel">
              <Empty title="No shorts yet" />
            </div>
          ) : null}
        </div>
      ) : null}

      {tab === "followers" ? (
        <div className="list">
          {followers.map((follower) => (
            <div key={follower.userId} className="list-item inline">
              <Avatar name={follower.username} url={follower.avatarUrl} size={38} />
              <div style={{ flex: 1 }}>
                <strong>{follower.displayName ?? follower.username}</strong>
                <div className="muted" style={{ fontSize: "0.8rem" }}>
                  @{follower.username}
                </div>
              </div>
              {follower.subscribed ? <span className="badge" data-tone="accent">subscriber</span> : null}
              {follower.closeFriend ? <span className="badge" data-tone="warm">close friend</span> : null}
            </div>
          ))}
          {followers.length === 0 ? (
            <div className="panel">
              <Empty title="No followers yet" />
            </div>
          ) : null}
        </div>
      ) : null}
    </Shell>
  );
}

export default function ProfilePage() {
  // useSearchParams needs a Suspense boundary or `next build` fails the static
  // prerender pass for this route.
  return (
    <Suspense fallback={<Loading rows={4} />}>
      <ProfileBody />
    </Suspense>
  );
}
