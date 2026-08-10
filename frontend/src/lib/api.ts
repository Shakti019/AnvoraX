import type {
  AnonymousIdentityResponse,
  ApiEnvelope,
  AuthResponse,
  BookmarkResponse,
  Celebrity,
  CelebrityBadge,
  CelebrityBoard,
  CelebrityStanding,
  ChannelCard,
  CommentResponse,
  CommunityCard,
  ConversationCard,
  CreatePostRequest,
  CreatorAnalytics,
  CreatorProfile,
  Dashboard,
  EngagementState,
  FeedResponse,
  FollowState,
  FollowUser,
  IdentityMode,
  IdentityOverview,
  MeResponse,
  MessageCard,
  NotificationItem,
  NotificationPreferences,
  PageData,
  PlatformAnalytics,
  PostResponse,
  ReportCard,
  SearchResponse,
  ShortResponse,
  StoryReel,
  StoryResponse,
  SwitchIdentityResponse,
  UploadedMedia,
  UploadLimits,
  UserResponse,
  VideoResponse,
} from "./types";

export const BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080/api/v1";

const ACCESS_KEY = "anvorax.accessToken";
const REFRESH_KEY = "anvorax.refreshToken";
const MODE_KEY = "anvorax.mode";

/**
 * Tokens live in localStorage rather than memory so a refresh of the tab does
 * not sign the user out. The refresh token is only ever sent to /auth/refresh.
 */
export const tokens = {
  access: () => (typeof window === "undefined" ? null : window.localStorage.getItem(ACCESS_KEY)),
  refresh: () => (typeof window === "undefined" ? null : window.localStorage.getItem(REFRESH_KEY)),
  mode: (): IdentityMode => {
    if (typeof window === "undefined") return "PUBLIC";
    return (window.localStorage.getItem(MODE_KEY) as IdentityMode) ?? "PUBLIC";
  },
  set(access: string, refresh: string | null, mode: IdentityMode) {
    window.localStorage.setItem(ACCESS_KEY, access);
    if (refresh) window.localStorage.setItem(REFRESH_KEY, refresh);
    window.localStorage.setItem(MODE_KEY, mode);
    window.dispatchEvent(new Event("anvorax:auth"));
  },
  /** Switching identity rotates the access token only — the refresh token stays bound to the real account. */
  setAccess(access: string, mode: IdentityMode) {
    window.localStorage.setItem(ACCESS_KEY, access);
    window.localStorage.setItem(MODE_KEY, mode);
    window.dispatchEvent(new Event("anvorax:auth"));
  },
  clear() {
    window.localStorage.removeItem(ACCESS_KEY);
    window.localStorage.removeItem(REFRESH_KEY);
    window.localStorage.removeItem(MODE_KEY);
    window.dispatchEvent(new Event("anvorax:auth"));
  },
};

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors: Record<string, string>;

  constructor(
    status: number,
    code: string,
    message: string,
    fieldErrors: Record<string, string> = {},
    cause?: unknown,
  ) {
    super(message, { cause });
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

/**
 * One in-flight refresh at a time. Without this, a page that fires six requests
 * on mount would burn six refresh tokens and five of them would lose the race.
 */
let refreshInFlight: Promise<boolean> | null = null;

async function runRefresh(): Promise<boolean> {
  const refreshToken = tokens.refresh();
  if (!refreshToken) return false;

  let response: Response;
  try {
    response = await fetch(`${BASE_URL}/auth/refresh`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken }),
    });
  } catch {
    // An unreachable server says nothing about whether the token is still
    // valid, so it must not cost the user their session.
    return false;
  }
  if (!response.ok) {
    tokens.clear();
    return false;
  }
  const envelope = (await response.json().catch(() => null)) as ApiEnvelope<AuthResponse> | null;
  if (!envelope?.data?.accessToken) {
    tokens.clear();
    return false;
  }
  tokens.set(envelope.data.accessToken, envelope.data.refreshToken, envelope.data.mode);
  return true;
}

function refreshOnce(): Promise<boolean> {
  if (!refreshInFlight) {
    refreshInFlight = runRefresh().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

type RequestOptions = Omit<RequestInit, "body"> & { body?: unknown; auth?: boolean };

async function send(path: string, options: RequestOptions, retry: boolean): Promise<Response> {
  const token = tokens.access();
  const isForm = options.body instanceof FormData;

  const headers: Record<string, string> = {
    ...(isForm ? {} : { "Content-Type": "application/json" }),
    ...(token && options.auth !== false ? { Authorization: `Bearer ${token}` } : {}),
    ...((options.headers as Record<string, string>) ?? {}),
  };

  let response: Response;
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      ...options,
      headers,
      body: isForm ? (options.body as FormData) : options.body ? JSON.stringify(options.body) : undefined,
    });
  } catch (cause) {
    // fetch rejects with a bare TypeError for a dropped connection, a CORS
    // refusal or a server that is not running. Callers branch on ApiError, so a
    // transport failure has to arrive as one rather than as an unrecognised
    // throw that every catch block reports as "something went wrong".
    throw new ApiError(0, "NETWORK_ERROR", "Could not reach the server. Check your connection.", {}, cause);
  }

  // A 401 on an authenticated call means the 15-minute access token aged out;
  // swap it for a fresh one and replay the request exactly once.
  if (response.status === 401 && retry && options.auth !== false && tokens.refresh()) {
    if (await refreshOnce()) {
      return send(path, options, false);
    }
  }
  return response;
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await send(path, options, true);

  if (response.status === 204) return undefined as T;

  const payload = await response.json().catch(() => null);

  if (!response.ok) {
    const error = payload as { code?: string; message?: string; fieldErrors?: Record<string, string> } | null;
    throw new ApiError(
      response.status,
      error?.code ?? "REQUEST_FAILED",
      error?.message ?? `Request failed with status ${response.status}`,
      error?.fieldErrors ?? {},
    );
  }
  // A 2xx that is not the documented envelope — an HTML error page from a proxy,
  // a truncated body — would otherwise be read as `undefined.data` and blamed on
  // the component that asked for the data. `data` itself is absent on void
  // endpoints, so `success` is what identifies an envelope.
  if (payload === null || typeof payload !== "object" || !("success" in payload)) {
    throw new ApiError(response.status, "MALFORMED_RESPONSE", "The server returned an unreadable response");
  }
  return (payload as ApiEnvelope<T>).data;
}

const q = encodeURIComponent;
const page = (p = 0, s = 20) => `page=${p}&size=${s}`;

export const api = {
  /* ------------------------------------------------------------- auth */
  register: (body: { email: string; username: string; password: string; displayName?: string }) =>
    request<AuthResponse>("/auth/register", { method: "POST", body, auth: false }),
  login: (body: { email: string; password: string }) =>
    request<AuthResponse>("/auth/login", { method: "POST", body, auth: false }),
  logout: (refreshToken: string) =>
    request<void>("/auth/logout", { method: "POST", body: { refreshToken } }),
  me: () => request<MeResponse>("/auth/me"),

  /* --------------------------------------------------------- identity */
  identityOverview: () => request<IdentityOverview>("/identity/me"),
  createAnonymousIdentity: () => request<AnonymousIdentityResponse>("/identity/anonymous", { method: "POST" }),
  switchIdentity: (mode: IdentityMode) =>
    request<SwitchIdentityResponse>("/identity/switch", { method: "POST", body: { mode } }),

  /* ------------------------------------------------------------ users */
  currentUser: () => request<UserResponse>("/users/me"),
  updateCurrentUser: (body: { displayName?: string; avatarUrl?: string; bio?: string }) =>
    request<UserResponse>("/users/me", { method: "PATCH", body }),
  userByUsername: (username: string) => request<UserResponse>(`/users/${q(username)}`),

  /* ---------------------------------------------------------- profile */
  profile: (username: string) => request<CreatorProfile>(`/profiles/${q(username)}`),
  updateProfile: (body: Record<string, unknown>) =>
    request<CreatorProfile>("/profiles/me", { method: "PATCH", body }),
  follow: (username: string) => request<FollowState>(`/profiles/${q(username)}/follow`, { method: "POST" }),
  unfollow: (username: string) => request<FollowState>(`/profiles/${q(username)}/follow`, { method: "DELETE" }),
  subscribe: (username: string) => request<FollowState>(`/profiles/${q(username)}/subscribe`, { method: "POST" }),
  unsubscribe: (username: string) => request<FollowState>(`/profiles/${q(username)}/subscribe`, { method: "DELETE" }),
  followers: (username: string, p = 0) =>
    request<PageData<FollowUser>>(`/profiles/${q(username)}/followers?${page(p, 30)}`),
  following: (username: string, p = 0) =>
    request<PageData<FollowUser>>(`/profiles/${q(username)}/following?${page(p, 30)}`),
  closeFriends: () => request<FollowUser[]>("/profiles/me/close-friends"),
  addCloseFriend: (username: string) =>
    request<void>(`/profiles/me/close-friends/${q(username)}`, { method: "POST" }),
  removeCloseFriend: (username: string) =>
    request<void>(`/profiles/me/close-friends/${q(username)}`, { method: "DELETE" }),

  /* ------------------------------------------------------------ posts */
  createPost: (body: CreatePostRequest) => request<PostResponse>("/posts", { method: "POST", body }),
  post: (postId: string) => request<PostResponse>(`/posts/${q(postId)}`),
  updatePost: (postId: string, body: { text?: string; visibility?: string }) =>
    request<PostResponse>(`/posts/${q(postId)}`, { method: "PATCH", body }),
  deletePost: (postId: string) => request<void>(`/posts/${q(postId)}`, { method: "DELETE" }),
  postFeed: (p = 0) => request<PageData<PostResponse>>(`/posts/feed?${page(p)}`),
  postExplore: (p = 0) => request<PageData<PostResponse>>(`/posts/explore?${page(p)}`),
  postsBy: (username: string, p = 0) =>
    request<PageData<PostResponse>>(`/posts/by/${q(username)}?${page(p)}`),
  postsByHashtag: (hashtag: string, p = 0) =>
    request<PageData<PostResponse>>(`/posts/hashtag/${q(hashtag)}?${page(p)}`),
  postThread: (postId: string) => request<PostResponse[]>(`/posts/${q(postId)}/thread`),
  mentions: (p = 0) => request<PageData<PostResponse>>(`/posts/mentions?${page(p)}`),

  /* --------------------------------------------------------- comments */
  comments: (contentType: string, contentId: string, p = 0) =>
    request<PageData<CommentResponse>>(`/comments/${q(contentType)}/${q(contentId)}?${page(p)}`),
  addComment: (contentType: string, contentId: string, body: { text: string; parentCommentId?: string }) =>
    request<CommentResponse>(`/comments/${q(contentType)}/${q(contentId)}`, { method: "POST", body }),
  commentReplies: (commentId: string, p = 0) =>
    request<PageData<CommentResponse>>(`/comments/${q(commentId)}/replies?${page(p)}`),
  deleteComment: (commentId: string) => request<void>(`/comments/${q(commentId)}`, { method: "DELETE" }),

  /* ----------------------------------------------------------- videos */
  videoExplore: (p = 0) => request<PageData<VideoResponse>>(`/videos/explore?${page(p, 24)}`),
  videoSubscriptions: (p = 0) => request<PageData<VideoResponse>>(`/videos/subscriptions?${page(p, 24)}`),
  video: (videoId: string) => request<VideoResponse>(`/videos/${q(videoId)}`),
  videosBy: (username: string, p = 0) =>
    request<PageData<VideoResponse>>(`/videos/by/${q(username)}?${page(p, 24)}`),
  createVideo: (body: Record<string, unknown>) => request<VideoResponse>("/videos", { method: "POST", body }),
  updateVideo: (videoId: string, body: Record<string, unknown>) =>
    request<VideoResponse>(`/videos/${q(videoId)}`, { method: "PATCH", body }),
  deleteVideo: (videoId: string) => request<void>(`/videos/${q(videoId)}`, { method: "DELETE" }),
  recordVideoView: (videoId: string) => request<void>(`/videos/${q(videoId)}/view`, { method: "POST" }),
  saveProgress: (videoId: string, seconds: number) =>
    request<void>(`/videos/${q(videoId)}/progress`, { method: "POST", body: { positionSeconds: seconds } }),
  watchHistory: (p = 0) => request<PageData<VideoResponse>>(`/videos/history?${page(p, 24)}`),
  continueWatching: () => request<VideoResponse[]>("/videos/continue-watching"),

  /* ----------------------------------------------------------- shorts */
  shortsFeed: (p = 0) => request<PageData<ShortResponse>>(`/shorts/feed?${page(p, 10)}`),
  shortsTrending: (p = 0) => request<PageData<ShortResponse>>(`/shorts/trending?${page(p, 10)}`),
  shortsFollowing: (p = 0) => request<PageData<ShortResponse>>(`/shorts/following?${page(p, 10)}`),
  createShort: (body: Record<string, unknown>) => request<ShortResponse>("/shorts", { method: "POST", body }),
  updateShort: (shortId: string, body: Record<string, unknown>) =>
    request<ShortResponse>(`/shorts/${q(shortId)}`, { method: "PATCH", body }),
  deleteShort: (shortId: string) => request<void>(`/shorts/${q(shortId)}`, { method: "DELETE" }),
  recordShortView: (shortId: string, completed: boolean, watchedSeconds: number) =>
    request<void>(`/shorts/${q(shortId)}/view`, { method: "POST", body: { completed, watchedSeconds } }),
  shareShort: (shortId: string) => request<void>(`/shorts/${q(shortId)}/share`, { method: "POST" }),

  /* ---------------------------------------------------------- stories */
  storyReels: () => request<StoryReel[]>("/stories/reels"),
  myStories: () => request<StoryResponse[]>("/stories/me"),
  createStory: (body: Record<string, unknown>) => request<StoryResponse>("/stories", { method: "POST", body }),
  markStorySeen: (storyId: string) => request<void>(`/stories/${q(storyId)}/seen`, { method: "POST" }),
  deleteStory: (storyId: string) => request<void>(`/stories/${q(storyId)}`, { method: "DELETE" }),

  /* ------------------------------------------------------- engagement */
  like: (contentType: string, contentId: string) =>
    request<EngagementState>(`/engagement/${q(contentType)}/${q(contentId)}/like`, { method: "POST" }),
  dislike: (contentType: string, contentId: string) =>
    request<EngagementState>(`/engagement/${q(contentType)}/${q(contentId)}/dislike`, { method: "POST" }),
  clearReaction: (contentType: string, contentId: string) =>
    request<EngagementState>(`/engagement/${q(contentType)}/${q(contentId)}/reaction`, { method: "DELETE" }),
  bookmark: (contentType: string, contentId: string, collection?: string) =>
    request<EngagementState>(`/engagement/${q(contentType)}/${q(contentId)}/bookmark`, {
      method: "POST",
      body: { collection },
    }),
  removeBookmark: (contentType: string, contentId: string) =>
    request<EngagementState>(`/engagement/${q(contentType)}/${q(contentId)}/bookmark`, { method: "DELETE" }),
  bookmarks: (collection?: string, p = 0) =>
    request<PageData<BookmarkResponse>>(
      `/engagement/bookmarks?${page(p, 30)}${collection ? `&collection=${q(collection)}` : ""}`,
    ),
  bookmarkCollections: () => request<string[]>("/engagement/bookmarks/collections"),

  /* ---------------------------------------------------- notifications */
  notifications: (p = 0, unreadOnly = false) =>
    request<PageData<NotificationItem>>(`/notifications?${page(p, 30)}&unreadOnly=${unreadOnly}`),
  unreadCount: () => request<{ unread: number }>("/notifications/unread-count"),
  markNotificationRead: (id: string) => request<void>(`/notifications/${q(id)}/read`, { method: "POST" }),
  markAllNotificationsRead: () => request<void>("/notifications/read-all", { method: "POST" }),
  deleteNotification: (id: string) => request<void>(`/notifications/${q(id)}`, { method: "DELETE" }),
  notificationPreferences: () => request<NotificationPreferences>("/notifications/preferences"),
  updateNotificationPreferences: (body: Partial<NotificationPreferences>) =>
    request<NotificationPreferences>("/notifications/preferences", { method: "PATCH", body }),

  /* ------------------------------------------------------------- chat */
  conversations: (p = 0) => request<PageData<ConversationCard>>(`/chat/conversations?${page(p, 30)}`),
  conversation: (id: string) => request<ConversationCard>(`/chat/conversations/${q(id)}`),
  messages: (id: string, p = 0) =>
    request<PageData<MessageCard>>(`/chat/conversations/${q(id)}/messages?${page(p, 40)}`),
  sendMessage: (id: string, body: { text?: string; mediaKeys?: string[]; replyToMessageId?: string }) =>
    request<MessageCard>(`/chat/conversations/${q(id)}/messages`, { method: "POST", body }),
  createConversation: (body: { participantHandles: string[]; title?: string }) =>
    request<ConversationCard>("/chat/conversations", { method: "POST", body }),
  markConversationRead: (id: string) => request<void>(`/chat/conversations/${q(id)}/read`, { method: "POST" }),

  /* -------------------------------------------------------- community */
  communities: (p = 0) => request<PageData<CommunityCard>>(`/communities?${page(p, 24)}`),
  community: (slug: string) => request<CommunityCard>(`/communities/${q(slug)}`),
  communityChannels: (slug: string) => request<ChannelCard[]>(`/communities/${q(slug)}/channels`),
  createCommunity: (body: { name: string; description?: string; visibility?: string }) =>
    request<CommunityCard>("/communities", { method: "POST", body }),
  joinCommunity: (slug: string) => request<CommunityCard>(`/communities/${q(slug)}/join`, { method: "POST" }),
  leaveCommunity: (slug: string) => request<void>(`/communities/${q(slug)}/leave`, { method: "DELETE" }),

  /* ----------------------------------------------------------- search */
  search: (query: string) => request<SearchResponse>(`/search?query=${q(query)}`),
  trending: () => request<SearchResponse>("/search/trending"),

  /* -------------------------------------------------------- celebrity */
  celebrityBoard: () => request<CelebrityBoard>("/celebrity"),
  celebrityCurrent: () => request<Celebrity | null>("/celebrity/current"),
  celebrityLeaderboard: () => request<CelebrityStanding[]>("/celebrity/leaderboard"),
  celebrityBadge: (actorId: string) => request<CelebrityBadge>(`/celebrity/badge/${q(actorId)}`),

  /* -------------------------------------------------- recommendations */
  recommendedFeed: () => request<FeedResponse>("/recommendations/feed"),
  recommendedExplore: () => request<FeedResponse>("/recommendations/explore"),

  /* ------------------------------------------------------- moderation */
  report: (body: { targetType: string; targetId: string; reason: string; details?: string }) =>
    request<ReportCard>("/moderation/reports", { method: "POST", body }),
  reviewQueue: (p = 0) => request<PageData<ReportCard>>(`/moderation/review-queue?${page(p, 30)}`),
  resolveReport: (reportId: string, body: { decision: string; note?: string }) =>
    request<ReportCard>(`/moderation/reports/${q(reportId)}/resolve`, { method: "POST", body }),
  deAnonymize: (body: { anonymousIdentityId: string; justification: string }) =>
    request<Record<string, string>>("/moderation/de-anonymize", { method: "POST", body }),

  /* ---------------------------------------------- analytics and admin */
  creatorAnalytics: () => request<CreatorAnalytics>("/analytics/me"),
  platformAnalytics: () => request<PlatformAnalytics>("/analytics/platform"),
  dashboard: () => request<Dashboard>("/admin/dashboard"),

  /* ------------------------------------------------------------ media */
  uploadLimits: () => request<UploadLimits>("/media/limits"),

  async upload(file: File, folder = "uploads"): Promise<UploadedMedia> {
    const form = new FormData();
    form.append("file", file);
    form.append("folder", folder);
    return request<UploadedMedia>("/media/upload", { method: "POST", body: form });
  },
};
