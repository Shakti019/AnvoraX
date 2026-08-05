/**
 * AnvoraX <b>auth</b> module - registration, login, and session lifecycle.
 *
 * <p>Access tokens are short-lived JWTs; refresh tokens are opaque random
 * strings stored only as SHA-256 digests and rotated on every use. Sessions are
 * always bound to the real user, never to an anonymous identity, so revoking a
 * session cannot be escaped by switching modes.
 */
package com.anvorax.auth;
