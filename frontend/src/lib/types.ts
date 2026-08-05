export type ApiEnvelope<T> = {
  success: boolean;
  message: string | null;
  data: T;
  timestamp: string;
};

export type PageData<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
};

export type IdentityMode = "PUBLIC" | "ANONYMOUS";

export type Visibility = "PUBLIC" | "FOLLOWERS" | "PRIVATE" | "UNLISTED";

export type ContentType = "POST" | "VIDEO" | "SHORT" | "STORY" | "COMMENT" | "CHAT_MESSAGE";

/** The only shape an author is ever serialized in — never carries a real user id for an anonymous author. */
export type AuthorView = {
  actorId: string;
  handle: string;
  displayName: string;
  avatarUrl: string | null;
  anonymous: boolean;
};

export type MediaItem = {
  key: string;
  url: string | null;
  kind: "IMAGE" | "VIDEO" | "AUDIO" | "FILE" | null;
  mimeType?: string | null;
  sizeBytes?: number | null;
  width?: number | null;
  height?: number | null;
  duration?: number | null;
};

export type UploadedMedia = {
  key: string;
  url: string;
  kind: "IMAGE" | "VIDEO" | "AUDIO" | "FILE";
  sizeBytes: number;
  contentType: string | null;
};

/** Per-kind ceilings in bytes, so the client can reject a file before uploading it. */
export type UploadLimits = {
  image: number;
  video: number;
  audio: number;
  file: number;
};

/* ---------------------------------------------------------------- auth */

export type UserResponse = {
  id: string;
  username: string;
  email: string | null;
  displayName: string | null;
  avatarUrl: string | null;
  bio: string | null;
  emailVerified: boolean;
  status: string;
  createdAt: string | null;
};

export type AuthResponse = {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  mode: IdentityMode;
  user: UserResponse;
};

/** `email` and `username` are absent while the active mode is ANONYMOUS. */
export type MeResponse = {
  identityId: string;
  mode: IdentityMode;
  handle: string;
  displayName: string | null;
  avatarUrl: string | null;
  email?: string | null;
  username?: string | null;
  roles: string[];
};

export type AnonymousIdentityResponse = {
  id: string;
  handle: string;
  avatarSeed: string | null;
  active: boolean;
  createdAt: string | null;
};

export type PublicUserResponse = {
  id: string;
  username: string;
  displayName: string | null;
  avatarUrl: string | null;
  bio: string | null;
};

export type IdentityOverview = {
  activeMode: IdentityMode;
  publicIdentity: PublicUserResponse | null;
  anonymousIdentity: AnonymousIdentityResponse | null;
};

export type SwitchIdentityResponse = {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  mode: IdentityMode;
  displayHandle: string;
};

/* ------------------------------------------------------------- content */

/** Derived server-side from what the post actually holds — never stored. */
export type PostType = "TEXT" | "IMAGE" | "GALLERY" | "VIDEO" | "AUDIO" | "REPOST" | "REPLY";

export type PostResponse = {
  id: string;
  author: AuthorView | null;
  type: PostType;
  title: string | null;
  text: string | null;
  media: MediaItem[];
  hashtags: string[];
  mentions: string[];
  visibility: Visibility;
  communityId: string | null;
  channelId: string | null;
  replyToId: string | null;
  rootId: string | null;
  repostOf: PostResponse | null;
  likeCount: number;
  dislikeCount: number;
  commentCount: number;
  replyCount: number;
  repostCount: number;
  viewCount: number;
  bookmarkCount: number;
  edited: boolean;
  pinned: boolean;
  flagged: boolean;
  createdAt: string | null;
  updatedAt: string | null;
  liked: boolean;
  disliked: boolean;
  bookmarked: boolean;
  own: boolean;
};

export type CreatePostRequest = {
  title?: string;
  text?: string;
  mediaKeys?: string[];
  visibility?: Visibility;
  replyToId?: string;
  repostOfId?: string;
  communityId?: string;
  channelId?: string;
};

export type CommentResponse = {
  id: string;
  author: AuthorView | null;
  targetType: ContentType;
  targetId: string;
  text: string;
  parentCommentId: string | null;
  rootCommentId: string | null;
  depth: number;
  mentions: string[];
  likeCount: number;
  dislikeCount: number;
  replyCount: number;
  pinned: boolean;
  edited: boolean;
  flagged: boolean;
  createdAt: string | null;
  liked: boolean;
  disliked: boolean;
  own: boolean;
  replies: CommentResponse[];
};

export type VideoResponse = {
  id: string;
  author: AuthorView | null;
  title: string;
  description: string | null;
  videoUrl: string | null;
  thumbnailUrl: string | null;
  duration: number;
  category: string | null;
  tags: string[];
  status: string;
  visibility: Visibility;
  membersOnly: boolean;
  commentsEnabled: boolean;
  viewCount: number;
  likeCount: number;
  dislikeCount: number;
  commentCount: number;
  bookmarkCount: number;
  flagged: boolean;
  createdAt: string | null;
  liked: boolean;
  disliked: boolean;
  bookmarked: boolean;
  own: boolean;
  resumeAt: number | null;
};

export type ShortResponse = {
  id: string;
  author: AuthorView | null;
  caption: string | null;
  videoUrl: string | null;
  thumbnailUrl: string | null;
  duration: number;
  hashtags: string[];
  mentions: string[];
  soundId: string | null;
  soundName: string | null;
  remixOfId: string | null;
  remixCount: number;
  visibility: Visibility;
  allowRemix: boolean;
  commentsEnabled: boolean;
  viewCount: number;
  likeCount: number;
  dislikeCount: number;
  commentCount: number;
  bookmarkCount: number;
  shareCount: number;
  flagged: boolean;
  createdAt: string | null;
  liked: boolean;
  disliked: boolean;
  bookmarked: boolean;
  own: boolean;
};

export type StoryResponse = {
  id: string;
  author: AuthorView | null;
  caption: string | null;
  media: MediaItem | null;
  linkUrl: string | null;
  linkLabel: string | null;
  backgroundColor: string | null;
  visibility: Visibility;
  closeFriendsOnly: boolean;
  allowReplies: boolean;
  createdAt: string | null;
  expiresAt: string | null;
  highlightId: string | null;
  viewCount: number;
  likeCount: number;
  replyCount: number;
  seen: boolean;
  liked: boolean;
  own: boolean;
};

export type StoryReel = {
  author: AuthorView | null;
  stories: StoryResponse[];
  allSeen: boolean;
  latestAt: string | null;
};

/* ------------------------------------------------------------- profile */

export type CreatorProfile = {
  userId: string;
  username: string;
  displayName: string | null;
  avatarUrl: string | null;
  bio: string | null;
  bannerUrl: string | null;
  location: string | null;
  websiteUrl: string | null;
  tagline: string | null;
  followerCount: number;
  followingCount: number;
  subscriberCount: number;
  contentCount: number;
  totalViews: number;
  followedByViewer: boolean;
  subscribedByViewer: boolean;
  /** Never null — `reigning: false, rank: null` for the vast majority of profiles. */
  celebrity: CelebrityBadge;
};

/* ---------------------------------------------------------- celebrity */

/**
 * The rotating 24-hour platform spotlight. Scores are recomputed server-side
 * every couple of minutes; nothing here is stable enough to cache.
 */
export type CelebrityBadge = {
  reigning: boolean;
  rank: number | null;
  score: number;
  reason: string | null;
  since: string | null;
};

export type CelebrityStanding = {
  rank: number;
  actor: AuthorView;
  score: number;
  likes: number;
  comments: number;
  views: number;
  followers: number;
  supporters: number;
  topContentType: ContentType | "USER" | null;
  topContentId: string | null;
  topContentTitle: string | null;
  reason: string;
  reigning: boolean;
};

export type Celebrity = {
  actor: AuthorView;
  score: number;
  runnerUpScore: number;
  peakScore: number;
  lead: number;
  likes: number;
  comments: number;
  views: number;
  followers: number;
  supporters: number;
  topContentType: ContentType | "USER" | null;
  topContentId: string | null;
  topContentTitle: string | null;
  reason: string;
  highlight: string | null;
  crownedAt: string | null;
  heldForMinutes: number;
  previousHandle: string | null;
};

export type CelebrityHandover = {
  handle: string;
  displayName: string | null;
  avatarUrl: string | null;
  score: number;
  reason: string;
  startedAt: string | null;
  endedAt: string | null;
  reigning: boolean;
};

export type CelebrityBoard = {
  celebrity: Celebrity | null;
  standings: CelebrityStanding[];
  recentHandovers: CelebrityHandover[];
  computedAt: string | null;
  windowHours: number;
  minScore: number;
  takeoverMargin: number;
};

export type FollowState = {
  following: boolean;
  subscribed: boolean;
  closeFriend: boolean;
  followerCount: number;
};

export type FollowUser = {
  userId: string;
  username: string;
  displayName: string | null;
  avatarUrl: string | null;
  subscribed: boolean;
  closeFriend: boolean;
  since: string | null;
};

/* -------------------------------------------------------- engagement */

export type EngagementState = {
  contentType: ContentType;
  contentId: string;
  myReaction: "LIKE" | "DISLIKE" | null;
  bookmarked: boolean;
  likeCount: number;
  dislikeCount: number;
};

export type BookmarkResponse = {
  id: string;
  contentType: ContentType;
  contentId: string;
  collection: string | null;
  createdAt: string | null;
};

/* ----------------------------------------------------- notifications */

export type NotificationItem = {
  id: string;
  type: string;
  actorId: string | null;
  actorHandle: string | null;
  actorAnonymous: boolean;
  contentType: ContentType | null;
  contentId: string | null;
  message: string;
  targetUrl: string | null;
  groupCount: number;
  read: boolean;
  createdAt: string | null;
};

export type NotificationPreferences = {
  followers: boolean;
  uploads: boolean;
  reactions: boolean;
  comments: boolean;
  mentions: boolean;
  chatMessages: boolean;
  emailDigest: boolean;
};

/* ------------------------------------------------------------- search */

export type SearchHit = {
  type: string;
  id: string;
  title: string;
  snippet: string | null;
  authorHandle: string | null;
  createdAt: string | null;
  score: number;
};

export type SearchResponse = {
  query: string;
  hits: SearchHit[];
  trending: SearchHit[];
};

export type FeedItem = SearchHit & { reason: string };

export type FeedResponse = {
  surface: string;
  items: FeedItem[];
};

/* ---------------------------------------------------- chat & community */

export type ConversationCard = {
  id: string;
  type: string;
  title: string | null;
  avatarUrl: string | null;
  participants: AuthorView[];
  admin: boolean;
  lastMessagePreview: string | null;
  lastMessageActorId: string | null;
  lastMessageAt: string | null;
  unreadCount: number;
  muted: boolean;
};

export type MessageCard = {
  id: string;
  conversationId: string;
  author: AuthorView | null;
  text: string | null;
  media: MediaItem[];
  replyToMessageId: string | null;
  replyToPreview: string | null;
  reactions: Record<string, string[]>;
  readByActorIds: string[];
  edited: boolean;
  deleted: boolean;
  own: boolean;
  createdAt: string | null;
};

export type CommunityCard = {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  avatarUrl: string | null;
  visibility: string;
  ownerUserId: string;
  ownerHandle: string | null;
  memberCount: number;
  channelCount: number;
  member: boolean;
  role: string | null;
};

export type ChannelCard = {
  id: string;
  slug: string;
  communityId: string;
  name: string;
  description: string | null;
  kind: string;
  memberCount: number;
  member: boolean;
};

/* -------------------------------------------- moderation & analytics */

export type ReportCard = {
  id: string;
  targetType: string;
  targetId: string;
  reporterUserId: string;
  reason: string;
  details: string | null;
  status: string;
  moderatorUserId: string | null;
  decision: string | null;
  note: string | null;
  createdAt: string | null;
  updatedAt: string | null;
};

export type PlatformAnalytics = {
  users: number;
  communities: number;
  channels: number;
  posts: number;
  videos: number;
  shorts: number;
  stories: number;
  comments: number;
  pendingReports: number;
  generatedAt: string;
};

export type CreatorAnalytics = {
  handle: string;
  posts: number;
  videos: number;
  shorts: number;
  stories: number;
  comments: number;
  followers: number;
  following: number;
  communities: number;
  topSignals: Array<{ label: string; value: number }>;
};

export type Dashboard = {
  platform: PlatformAnalytics;
  openReports: number;
  users: number;
  recentReports: ReportCard[];
};
