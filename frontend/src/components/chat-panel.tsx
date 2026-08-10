"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "@/lib/api";
import { messageOf, reportError } from "@/lib/errors";
import { timeAgo } from "@/lib/format";
import { useSession } from "@/lib/session";
import type { ConversationCard, MessageCard } from "@/lib/types";
import { AuthorChip, Avatar, Button, Empty, Loading } from "./ui";

/** How often the open thread is re-fetched. The STOMP socket replaces this later. */
const POLL_MS = 8_000;

/** Group chats carry a title; a DM is named after everyone who isn't you. */
function titleOf(conversation: ConversationCard, viewerActorId: string | undefined): string {
  if (conversation.title) return conversation.title;
  const others = conversation.participants.filter((person) => person.actorId !== viewerActorId);
  if (others.length === 0) return "Saved messages";
  return others.map((person) => person.displayName ?? person.handle).join(", ");
}

/** The messages half of the inbox. Lifted out of its old route so chat and communities can share one page. */
export function ChatPanel() {
  const { me } = useSession();
  const viewerActorId = me?.identityId;
  const [threads, setThreads] = useState<ConversationCard[]>([]);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [messages, setMessages] = useState<MessageCard[]>([]);
  const [text, setText] = useState("");
  const [loading, setLoading] = useState(true);
  const [starting, setStarting] = useState(false);
  const [handles, setHandles] = useState("");
  const [error, setError] = useState<string | null>(null);
  const scrollRef = useRef<HTMLDivElement>(null);

  const loadThreads = useCallback(async () => {
    try {
      const result = await api.conversations();
      setThreads(result.content);
      setActiveId((current) => current ?? result.content[0]?.id ?? null);
    } catch (cause) {
      // "No conversations yet" is a very different message from "we could not
      // reach the server", and only one of them invites the user to start one.
      reportError("conversations", cause);
      setThreads([]);
      setError(messageOf(cause, "Could not load your conversations."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadThreads();
  }, [loadThreads]);

  const loadMessages = useCallback(async (conversationId: string) => {
    let result;
    try {
      result = await api.messages(conversationId);
    } catch (cause) {
      // The transcript on screen stays as it is: a failed poll must not blank
      // out messages the user is reading.
      reportError("conversation messages", cause);
      return;
    }
    // The API returns newest-first for cursor paging; the transcript reads oldest-first.
    setMessages([...result.content].reverse());
  }, []);

  useEffect(() => {
    if (!activeId) return;
    void loadMessages(activeId);
    api.markConversationRead(activeId).catch((cause) => reportError("mark conversation read", cause));
    setThreads((existing) =>
      existing.map((thread) => (thread.id === activeId ? { ...thread, unreadCount: 0 } : thread)),
    );
    const timer = setInterval(() => {
      void loadMessages(activeId);
      void loadThreads();
    }, POLL_MS);
    return () => clearInterval(timer);
  }, [activeId, loadMessages, loadThreads]);

  // Pin to the newest message whenever the transcript grows.
  useEffect(() => {
    const element = scrollRef.current;
    if (element) element.scrollTop = element.scrollHeight;
  }, [messages.length, activeId]);

  const active = threads.find((thread) => thread.id === activeId) ?? null;

  const send = async () => {
    const body = text.trim();
    if (!body || !activeId) return;
    setText("");
    try {
      const sent = await api.sendMessage(activeId, { text: body });
      setMessages((existing) => [...existing, sent]);
    } catch (cause) {
      reportError("send message", cause);
      setText(body);
      setError(messageOf(cause, "Message failed to send"));
    }
  };

  const startConversation = async () => {
    const participants = handles
      .split(/[\s,]+/)
      .map((handle) => handle.replace(/^@/, "").trim())
      .filter(Boolean);
    if (participants.length === 0) return;
    try {
      const created = await api.createConversation({ participantHandles: participants });
      setHandles("");
      setStarting(false);
      setThreads((existing) => [created, ...existing.filter((thread) => thread.id !== created.id)]);
      setActiveId(created.id);
    } catch (cause) {
      reportError("create conversation", cause);
      setError(messageOf(cause, "Could not start that conversation"));
    }
  };

  return (
    <>
      <div className="row">
        <span className="muted">
          {threads.length} conversation{threads.length === 1 ? "" : "s"}
        </span>
        <Button small onClick={() => setStarting((open) => !open)}>
          {starting ? "Cancel" : "New message"}
        </Button>
      </div>

      {starting ? (
        <div className="panel inline" style={{ flexWrap: "nowrap" }}>
          <input
            className="field"
            placeholder="@handle, @another — comma or space separated"
            value={handles}
            onChange={(event) => setHandles(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") void startConversation();
            }}
          />
          <Button small onClick={() => void startConversation()} disabled={!handles.trim()}>
            Start
          </Button>
        </div>
      ) : null}

      {error ? <div className="alert">{error}</div> : null}
      {loading ? <Loading rows={3} /> : null}

      {!loading && threads.length === 0 ? (
        <div className="panel">
          <Empty glyph="✉" title="No conversations yet" hint="Start one with any handle on the platform." />
        </div>
      ) : (
        <div className="chat-layout">
          <div className="thread-list">
            {threads.map((thread) => (
              <button
                key={thread.id}
                type="button"
                className="thread-item"
                data-active={thread.id === activeId}
                onClick={() => setActiveId(thread.id)}
              >
                <Avatar
                  name={titleOf(thread, viewerActorId)}
                  url={thread.avatarUrl}
                  anonymous={thread.participants.some(
                    (person) => person.anonymous && person.actorId !== viewerActorId,
                  )}
                  size={38}
                />
                <div className="preview">
                  <div className="name">{titleOf(thread, viewerActorId)}</div>
                  <div className="last">{thread.lastMessagePreview ?? "No messages yet"}</div>
                </div>
                {thread.unreadCount > 0 ? <span className="pill">{thread.unreadCount}</span> : null}
              </button>
            ))}
          </div>

          <div className="chat-panel">
            <div className="chat-head row">
              <div className="inline" style={{ flexWrap: "nowrap" }}>
                {active ? (
                  <>
                    <Avatar name={titleOf(active, viewerActorId)} url={active.avatarUrl} size={34} />
                    <div>
                      <strong>{titleOf(active, viewerActorId)}</strong>
                      <div className="muted" style={{ fontSize: "0.78rem" }}>
                        {active.type.toLowerCase()} · {active.participants.length} participant
                        {active.participants.length === 1 ? "" : "s"}
                      </div>
                    </div>
                  </>
                ) : (
                  <strong>Select a conversation</strong>
                )}
              </div>
              {active?.lastMessageAt ? (
                <span className="muted" style={{ fontSize: "0.78rem" }}>
                  active {timeAgo(active.lastMessageAt)}
                </span>
              ) : null}
            </div>

            <div className="chat-scroll" ref={scrollRef}>
              {messages.map((message) => (
                <div key={message.id} className="bubble" data-own={message.own}>
                  {!message.own ? (
                    <div className="who">
                      <AuthorChip author={message.author} size={18} />
                      {message.author?.displayName ?? message.author?.handle}
                      {message.author?.anonymous ? (
                        <span className="badge" data-tone="anon">
                          anon
                        </span>
                      ) : null}
                    </div>
                  ) : null}
                  {message.replyToPreview ? (
                    <div className="muted" style={{ fontSize: "0.76rem", marginBottom: 4 }}>
                      ↩ {message.replyToPreview}
                    </div>
                  ) : null}
                  <div>{message.deleted ? <em>Message deleted</em> : message.text}</div>
                  {message.media.map((item) =>
                    item.kind === "IMAGE" && item.url ? (
                      // eslint-disable-next-line @next/next/no-img-element
                      <img
                        key={item.key}
                        src={item.url}
                        alt=""
                        style={{ width: "100%", borderRadius: 12, marginTop: 6 }}
                      />
                    ) : null,
                  )}
                  <div className="at">
                    {timeAgo(message.createdAt)}
                    {message.edited ? " · edited" : ""}
                  </div>
                </div>
              ))}

              {activeId && messages.length === 0 ? (
                <p className="muted" style={{ textAlign: "center" }}>
                  No messages yet — say something.
                </p>
              ) : null}
            </div>

            <div className="chat-compose">
              <input
                className="field"
                placeholder={activeId ? "Write a message…" : "Pick a conversation first"}
                disabled={!activeId}
                value={text}
                onChange={(event) => setText(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    void send();
                  }
                }}
              />
              <Button onClick={() => void send()} disabled={!activeId || !text.trim()}>
                Send
              </Button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
