"use client";

import Link from "next/link";
import { Suspense, useEffect, useState, type ReactNode } from "react";
import { CelebritySpotlight } from "@/components/celebrity";
import { FeedLightbox, asPost, asShort, asVideo, type FeedEntry } from "@/components/feed-grid";
import { DeleteButton } from "@/components/owner-actions";
import { Shell } from "@/components/shell";
import { StoryBar } from "@/components/story-bar";
import { Trending } from "@/components/trending";
import { api } from "@/lib/api";
import { compact, duration, timeAgo } from "@/lib/format";
import type { PostResponse, ShortResponse, VideoResponse } from "@/lib/types";
import { Avatar, Empty, Loading } from "@/components/ui";

function cover(post: PostResponse) {
  return post.media.find((item) => item.url && (item.kind === "IMAGE" || item.kind === "VIDEO")) ?? null;
}

// Each rail carries a content-type accent (set purely via CSS off data-rail) so
// video / short / post / tweet read as distinct lanes without ever drawing a box.
function RailSection({
  kicker,
  title,
  caption,
  rail,
  children,
}: {
  kicker: string;
  title: string;
  caption?: string;
  rail?: "video" | "short" | "post";
  children: React.ReactNode;
}) {
  return (
    <section className="rail-section" data-rail={rail}>
      <div className="rail-head">
        <div className="rail-heading">
          <span className="rail-kicker">{kicker}</span>
          <h2>{title}</h2>
        </div>
        {caption ? <p className="rail-caption">{caption}</p> : null}
      </div>
      <div className="rail-track" data-rail={rail}>{children}</div>
    </section>
  );
}

function VideoCard({ video, onOpen, onRemoved }: { video: VideoResponse; onOpen: () => void; onRemoved?: (id: string) => void }) {
  const profileHref = video.author?.handle ? `/profile/${video.author.handle}` : "/home";
  return (
    <article className="home-card home-card--video">
      <button type="button" className="home-card-media" onClick={onOpen}>
        {video.thumbnailUrl ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={video.thumbnailUrl} alt="" loading="lazy" />
        ) : (
          <span className="home-card-fallback">▶</span>
        )}
        {video.duration ? <span className="home-stamp">{duration(video.duration)}</span> : null}
      </button>
      {video.own ? (
        <span className="tile-owner">
          <DeleteButton kind="video" id={video.id} compact onDeleted={onRemoved} />
        </span>
      ) : null}
      <div className="home-card-body">
        <Link href={profileHref} className="home-card-author">
          <Avatar name={video.author?.handle} url={video.author?.avatarUrl} size={36} />
          <span className="home-card-authorline">
            <strong className="clamp-1">{video.title}</strong>
            <span>@{video.author?.handle}</span>
          </span>
        </Link>
        <p className="home-card-meta">{compact(video.viewCount)} views · {timeAgo(video.createdAt)}</p>
      </div>
    </article>
  );
}

function ShortCard({ short, onRemoved }: { short: ShortResponse; onRemoved?: (id: string) => void }) {
  return (
    <article className="home-card home-card--short">
      <Link className="home-card-link" href="/shorts">
        <div className="home-card-media">
          {short.thumbnailUrl ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={short.thumbnailUrl} alt="" loading="lazy" />
          ) : (
            <span className="home-card-fallback">⚡</span>
          )}
          <span className="home-flag">Short</span>
        </div>
        <div className="home-card-body">
          {/* clamp-2 caps the caption at two lines instead of pushing card height */}
          <strong className="short-caption clamp-2">{short.caption ?? "Untitled"}</strong>
          <p className="home-card-meta">@{short.author?.handle} · {compact(short.viewCount)} views</p>
        </div>
      </Link>
      {short.own ? (
        <span className="tile-owner">
          <DeleteButton kind="short" id={short.id} compact onDeleted={onRemoved} />
        </span>
      ) : null}
    </article>
  );
}

function PostCard({ post, onOpen, onRemoved }: { post: PostResponse; onOpen: () => void; onRemoved?: (id: string) => void }) {
  const image = cover(post);
  const profileHref = post.author?.handle ? `/profile/${post.author.handle}` : "/home";

  return (
    <article className="home-card home-card--post">
      <button type="button" className="home-card-media" onClick={onOpen}>
        {image ? (
          image.kind === "VIDEO" ? (
            <video src={image.url ?? ""} muted preload="metadata" />
          ) : (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={image.url ?? ""} alt="" loading="lazy" />
          )
        ) : (
          <span className="home-card-fallback">✎</span>
        )}
      </button>
      {post.own ? (
        <span className="tile-owner">
          <DeleteButton kind="post" id={post.id} compact onDeleted={onRemoved} />
        </span>
      ) : null}
      <div className="home-card-body">
        <Link href={profileHref} className="home-card-author">
          <Avatar name={post.author?.handle} url={post.author?.avatarUrl} size={34} />
          <span className="home-card-authorline">
            <strong className="clamp-1">{post.author?.displayName ?? `@${post.author?.handle}`}</strong>
            <span>{timeAgo(post.createdAt)}</span>
          </span>
        </Link>
        <p className="home-card-meta clamp-2">{post.title ?? post.text?.slice(0, 120) ?? "Open post"}</p>
      </div>
    </article>
  );
}

function TextTweetCard({ post, onOpen, onRemoved }: { post: PostResponse; onOpen: () => void; onRemoved?: (id: string) => void }) {
  return (
    <div className="tweet-shell">
      <button type="button" className="tweet-row" onClick={onOpen}>
        <div className="tweet-head">
          <Avatar name={post.author?.handle} url={post.author?.avatarUrl} size={42} />
          <div>
            <strong>{post.author?.displayName ?? `@${post.author?.handle}`}</strong>
            <span>@{post.author?.handle} · {timeAgo(post.createdAt)}</span>
          </div>
        </div>

        {post.title ? <h3 className="clamp-1">{post.title}</h3> : null}
        <p className="clamp-3">{post.text}</p>

        <div className="tweet-meta">
          <span>♥ {compact(post.likeCount)}</span>
          <span>✎ {compact(post.commentCount)}</span>
          <span>◔ {compact(post.viewCount)}</span>
        </div>
      </button>
      {post.own ? (
        <span className="tile-owner">
          <DeleteButton kind="post" id={post.id} compact onDeleted={onRemoved} />
        </span>
      ) : null}
    </div>
  );
}

type HomeFilter = "for-you" | "videos" | "shorts" | "posts" | "tweets";

function HomeBody() {
  const [explorePosts, setExplorePosts] = useState<PostResponse[]>([]);
  const [videos, setVideos] = useState<VideoResponse[]>([]);
  const [shorts, setShorts] = useState<ShortResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState<FeedEntry | null>(null);
  const [activeFilter, setActiveFilter] = useState<HomeFilter>("for-you");

  useEffect(() => {
    let live = true;
    setLoading(true);
    Promise.allSettled([
      api.postExplore(0),
      api.videoExplore(0),
      api.shortsTrending(0),
    ]).then(([exp, vid, srt]) => {
      if (!live) return;
      if (exp.status === "fulfilled") {
        setExplorePosts(exp.value.content);
      }
      if (vid.status === "fulfilled") setVideos(vid.value.content);
      if (srt.status === "fulfilled") setShorts(srt.value.content);
      setLoading(false);
    });
    return () => {
      live = false;
    };
  }, []);

  // Delete only sticks if the item leaves the list it was rendered from. The
  // lightbox hands back a composite id ("post:abc"), the rail cards hand back a
  // bare id, so both shapes are accepted and split here.
  const dropEntry = (entryId: string) => {
    const [kind, id] = entryId.includes(":") ? entryId.split(":") : [null, entryId];
    if (kind === null || kind === "post") setExplorePosts((current) => current.filter((post) => post.id !== id));
    if (kind === null || kind === "video") setVideos((current) => current.filter((video) => video.id !== id));
    if (kind === null || kind === "short") setShorts((current) => current.filter((short) => short.id !== id));
  };

  const aside = (
    <div className="home-side-stack">
      <CelebritySpotlight compactMode />
      <StoryBar embedded />
      <Trending limit={7} />
    </div>
  );

  const longVideos = videos.slice(0, 8);
  const shortItems = shorts.slice(0, 8);
  const postItems = explorePosts.filter((post) => post.media.some((item) => item.url)).slice(0, 8);
  const tweetItems = explorePosts.filter((post) => !post.media.some((item) => item.url)).slice(0, 8);
  const recommendationEntries = [
    ...videos.map((video) => asVideo(video)),
    ...shorts.map((short) => asShort(short)),
    ...explorePosts.map((post) => asPost(post)),
  ];
  const filterOptions: { value: HomeFilter; label: string }[] = [
    { value: "for-you", label: "For you" },
    { value: "videos", label: "Videos" },
    { value: "shorts", label: "Shorts" },
    { value: "posts", label: "Posts" },
    { value: "tweets", label: "Community tweets" },
  ];
  const showVideos = activeFilter === "for-you" || activeFilter === "videos";
  const showShorts = activeFilter === "for-you" || activeFilter === "shorts";
  const showPosts = activeFilter === "for-you" || activeFilter === "posts";
  const showTweets = activeFilter === "for-you" || activeFilter === "tweets";

  const createAction = (
    <Link className="home-create button flame" href="/create">
      ＋ Create
    </Link>
  );

  return (
    <Shell title="" width="feed" aside={aside} className="home-shell" actions={createAction}>
      <div className="home-stage">
        {loading ? <Loading rows={3} /> : null}

        {!loading ? (
          <>
            <nav className="filter-row" aria-label="Feed filters">
              {filterOptions.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  className="filter-pill"
                  data-active={activeFilter === option.value}
                  onClick={() => setActiveFilter(option.value)}
                >
                  {option.label}
                </button>
              ))}
            </nav>

            {showVideos ? (
              <RailSection
                kicker="Recommended"
                title="Videos"
                rail="video"
                caption="Long-form clips stay in their own lane, just like a watch-next feed."
              >
                {longVideos.map((video) => (
                  <VideoCard
                    key={video.id}
                    video={video}
                    onOpen={() => setOpen(asVideo(video))}
                    onRemoved={dropEntry}
                  />
                ))}
              </RailSection>
            ) : null}

            {showShorts ? (
              <RailSection
                kicker="Fast"
                title="Shorts"
                rail="short"
                caption="Quick clips keep the motion going without overwhelming the page."
              >
                {shortItems.map((short) => (
                  <ShortCard key={short.id} short={short} onRemoved={dropEntry} />
                ))}
              </RailSection>
            ) : null}

            {showPosts ? (
              <RailSection
                kicker="Social"
                title="Posts"
                rail="post"
                caption="Photo and media posts stay in their own scrollable section."
              >
                {postItems.map((post) => (
                  <div key={post.id} className="rail-card-shell">
                    <PostCard post={post} onOpen={() => setOpen(asPost(post))} onRemoved={dropEntry} />
                  </div>
                ))}
              </RailSection>
            ) : null}

            {showTweets ? (
              <section className="tweet-section">
                <div className="rail-head tweet-headline">
                  <div className="rail-heading">
                    <span className="rail-kicker">Community</span>
                    <h2>Community tweets</h2>
                  </div>
                  <p className="rail-caption">Text-first updates stay separate so the feed feels clearer and easier to scan.</p>
                </div>
                <div className="tweet-track">
                  {tweetItems.map((post) => (
                    <div key={post.id} className="tweet-card">
                      <TextTweetCard post={post} onOpen={() => setOpen(asPost(post))} onRemoved={dropEntry} />
                    </div>
                  ))}
                </div>
              </section>
            ) : null}

            {longVideos.length === 0 && shortItems.length === 0 && postItems.length === 0 && tweetItems.length === 0 ? (
              <Empty glyph="✦" title="Nothing here yet" hint="Post something new or check back once the feed wakes up." />
            ) : null}
          </>
        ) : null}

        {open ? (
          <FeedLightbox
            item={open}
            onClose={() => setOpen(null)}
            recommendations={recommendationEntries.filter((entry) => entry.id !== open.id)}
            onSelect={(item) => setOpen(item)}
            onRemoved={dropEntry}
          />
        ) : null}
      </div>
    </Shell>
  );
}

export default function HomePage() {
  // useSearchParams needs a Suspense boundary or `next build` fails this
  // route's static prerender pass.
  return (
    <Suspense fallback={<Loading rows={4} />}>
      <HomeBody />
    </Suspense>
  );
}
