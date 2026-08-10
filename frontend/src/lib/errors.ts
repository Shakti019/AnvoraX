import { ApiError } from "./api";

/**
 * The text to put in front of the user for anything thrown by the api layer.
 * Server-authored messages are preferred — they name the actual rule that was
 * broken — and the fallback only covers failures that never reached the server.
 */
export function messageOf(cause: unknown, fallback: string): string {
  if (cause instanceof ApiError) return cause.message;
  if (cause instanceof Error && cause.message) return cause.message;
  return fallback;
}

/**
 * Records a failure the UI deliberately absorbs: background polling, view
 * counters, read receipts. Absorbed is not the same as unobserved — without
 * this the only trace of a broken endpoint is a screen that quietly renders
 * nothing, which is indistinguishable from having no data.
 */
export function reportError(context: string, cause: unknown): void {
  console.error(`[anvorax] ${context}`, cause);
}

/** True when the request never got an answer, as opposed to being refused by the server. */
export function isOffline(cause: unknown): boolean {
  return cause instanceof ApiError && cause.code === "NETWORK_ERROR";
}
