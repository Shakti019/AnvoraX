"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { ApiError } from "@/lib/api";
import { useSession } from "@/lib/session";
import { Alert, Button } from "./ui";

const PITCH = [
  ["Dual identity", "Post as yourself, or switch to a pseudonym the platform can moderate but never expose."],
  ["Every format", "Long-form video, shorts, posts, stories, comments and chat on one graph."],
  ["Built-in moderation", "Every write passes a content gate; de-anonymization is always audited."],
] as const;

/**
 * Sign in and sign up.
 *
 * <p>This used to be a bordered card sitting off to one side of a marketing
 * column, which meant the thing you actually came to do — type an email — was
 * never in the middle of the screen and was boxed inside another box. It is one
 * centred column now: the form is the page, the pitch sits quietly underneath,
 * and the fields are underlined rather than framed so the eye lands on the
 * label and the caret instead of on a rectangle.
 */
export function AuthForm({ intent }: { intent: "login" | "register" }) {
  const router = useRouter();
  const { login, register, ready, signedIn } = useSession();

  const [email, setEmail] = useState("");
  const [username, setUsername] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [password, setPassword] = useState("");
  const [reveal, setReveal] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (ready && signedIn) router.replace("/home");
  }, [ready, signedIn, router]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      if (intent === "login") {
        await login(email.trim(), password);
      } else {
        await register({
          email: email.trim(),
          username: username.trim(),
          password,
          displayName: displayName.trim() || undefined,
        });
      }
      router.replace("/home");
    } catch (cause) {
      if (cause instanceof ApiError) {
        setError(cause.message);
        setFieldErrors(cause.fieldErrors);
      } else {
        setError("Could not reach the AnvoraX API. Is the backend running on port 8080?");
      }
    } finally {
      setBusy(false);
    }
  };

  const login_ = intent === "login";

  return (
    <main className="auth-stage">
      {/* Purely decorative light — it is what keeps a borderless form from
          reading as an unfinished page. aria-hidden so a screen reader never
          announces it. */}
      <div className="auth-glow" aria-hidden="true">
        <span />
        <span />
      </div>

      <div className="auth-column">
        <Link href="/" className="auth-brand">
          <span className="auth-brand-mark">◆</span>
          AnvoraX
        </Link>

        <header className="auth-heading">
          <h1>{login_ ? "Welcome back" : "Create your account"}</h1>
          <p>
            {login_
              ? "Sign in to pick up exactly where you left off."
              : "One account, two faces — your anonymous identity is created the first time you switch."}
          </p>
        </header>

        <form className="auth-form" onSubmit={submit} noValidate={false}>
          <div className="auth-field" data-invalid={Boolean(fieldErrors.email)}>
            <label htmlFor="auth-email">Email</label>
            <input
              id="auth-email"
              type="email"
              autoComplete="email"
              autoFocus
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              placeholder="you@example.com"
            />
            {fieldErrors.email ? <small>{fieldErrors.email}</small> : null}
          </div>

          {!login_ ? (
            <div className="auth-row">
              <div className="auth-field" data-invalid={Boolean(fieldErrors.username)}>
                <label htmlFor="auth-username">Username</label>
                <input
                  id="auth-username"
                  required
                  minLength={3}
                  maxLength={30}
                  pattern="[a-zA-Z0-9_.]+"
                  autoComplete="username"
                  value={username}
                  onChange={(event) => setUsername(event.target.value)}
                  placeholder="creator_handle"
                />
                {fieldErrors.username ? <small>{fieldErrors.username}</small> : null}
              </div>

              <div className="auth-field">
                <label htmlFor="auth-display">
                  Display name <span>optional</span>
                </label>
                <input
                  id="auth-display"
                  maxLength={80}
                  autoComplete="name"
                  value={displayName}
                  onChange={(event) => setDisplayName(event.target.value)}
                  placeholder="How your name shows up"
                />
              </div>
            </div>
          ) : null}

          <div className="auth-field" data-invalid={Boolean(fieldErrors.password)}>
            <label htmlFor="auth-password">Password</label>
            <span className="auth-secret">
              <input
                id="auth-password"
                type={reveal ? "text" : "password"}
                autoComplete={login_ ? "current-password" : "new-password"}
                required
                minLength={8}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                placeholder={login_ ? "••••••••" : "At least 8 characters"}
              />
              <button
                type="button"
                onClick={() => setReveal((on) => !on)}
                aria-label={reveal ? "Hide password" : "Show password"}
              >
                {reveal ? "Hide" : "Show"}
              </button>
            </span>
            {fieldErrors.password ? <small>{fieldErrors.password}</small> : null}
          </div>

          {error ? <Alert>{error}</Alert> : null}

          <Button type="submit" disabled={busy} className="auth-submit">
            {busy ? "Working…" : login_ ? "Sign in" : "Create account"}
          </Button>
        </form>

        <p className="auth-switch">
          {login_ ? (
            <>
              New to AnvoraX? <Link href="/register">Create an account</Link>
            </>
          ) : (
            <>
              Already registered? <Link href="/login">Sign in</Link>
            </>
          )}
        </p>

        <ul className="auth-pitch-list">
          {PITCH.map(([title, body]) => (
            <li key={title}>
              <strong>{title}</strong>
              <span>{body}</span>
            </li>
          ))}
        </ul>
      </div>
    </main>
  );
}
