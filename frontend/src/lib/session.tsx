"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { ApiError, api, tokens } from "./api";
import { reportError } from "./errors";
import type { IdentityMode, IdentityOverview, MeResponse } from "./types";

type SessionState = {
  ready: boolean;
  me: MeResponse | null;
  identity: IdentityOverview | null;
  mode: IdentityMode;
  signedIn: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (input: { email: string; username: string; password: string; displayName?: string }) => Promise<void>;
  logout: () => Promise<void>;
  switchMode: (mode: IdentityMode) => Promise<void>;
  refreshMe: () => Promise<void>;
};

const SessionContext = createContext<SessionState | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false);
  const [me, setMe] = useState<MeResponse | null>(null);
  const [identity, setIdentity] = useState<IdentityOverview | null>(null);
  const [mode, setMode] = useState<IdentityMode>("PUBLIC");

  const load = useCallback(async () => {
    if (!tokens.access()) {
      setMe(null);
      setIdentity(null);
      setReady(true);
      return;
    }
    try {
      const current = await api.me();
      setMe(current);
      setMode(current.mode);
      // Failing to load the overview must not sign the user out — the anonymous
      // face is lazily created and simply may not exist yet.
      api.identityOverview().then(setIdentity).catch((cause) => {
        reportError("identity overview", cause);
        setIdentity(null);
      });
    } catch (cause) {
      // Only the server saying "this token is no good" ends the session. A
      // dropped connection or a 500 must leave the credentials alone, or a
      // thirty-second backend hiccup logs everybody out.
      const rejected = cause instanceof ApiError && (cause.status === 401 || cause.status === 403);
      reportError("session load", cause);
      if (rejected) {
        tokens.clear();
        setMe(null);
        setIdentity(null);
      }
    } finally {
      setReady(true);
    }
  }, []);

  useEffect(() => {
    void load();
    // Another tab signing in or out should not leave this one on a stale session.
    const onAuth = () => void load();
    window.addEventListener("storage", onAuth);
    return () => window.removeEventListener("storage", onAuth);
  }, [load]);

  const login = useCallback(
    async (email: string, password: string) => {
      const auth = await api.login({ email, password });
      tokens.set(auth.accessToken, auth.refreshToken, auth.mode);
      await load();
    },
    [load],
  );

  const register = useCallback(
    async (input: { email: string; username: string; password: string; displayName?: string }) => {
      const auth = await api.register(input);
      tokens.set(auth.accessToken, auth.refreshToken, auth.mode);
      await load();
    },
    [load],
  );

  const logout = useCallback(async () => {
    const refresh = tokens.refresh();
    if (refresh) {
      // Best-effort: a failed revoke must not trap the user in a signed-in shell.
      await api.logout(refresh).catch((cause) => reportError("refresh token revoke", cause));
    }
    tokens.clear();
    setMe(null);
    setIdentity(null);
    setMode("PUBLIC");
  }, []);

  const switchMode = useCallback(
    async (next: IdentityMode) => {
      if (next === "ANONYMOUS" && !identity?.anonymousIdentity) {
        await api.createAnonymousIdentity();
      }
      const result = await api.switchIdentity(next);
      tokens.setAccess(result.accessToken, result.mode);
      setMode(result.mode);
      await load();
    },
    [identity, load],
  );

  const value = useMemo<SessionState>(
    () => ({
      ready,
      me,
      identity,
      mode,
      signedIn: Boolean(me),
      login,
      register,
      logout,
      switchMode,
      refreshMe: load,
    }),
    [ready, me, identity, mode, login, register, logout, switchMode, load],
  );

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession(): SessionState {
  const context = useContext(SessionContext);
  if (!context) {
    throw new Error("useSession must be used inside <SessionProvider>");
  }
  return context;
}
