/**
 * AnvoraX <b>identity</b> module - the Dual Identity System.
 *
 * <p>Every user has exactly one real account ({@code com.anvorax.user}) and, at
 * most, one anonymous alter ego
 * ({@link com.anvorax.identity.entity.AnonymousIdentity}) created lazily the
 * first time they go anonymous. The alter ego row holds a foreign key to the
 * real account: that mapping is what lets moderation hold anonymous users
 * accountable, and every use of it is written to the audit trail by
 * {@link com.anvorax.identity.service.AnonymousIdentityService#resolveToUserId}.
 *
 * <p>The active face travels in the access token's {@code mode} claim. Other
 * modules should never read that claim directly — call
 * {@link com.anvorax.identity.service.IdentityContextResolver#requireActorId()}
 * and attribute content to whatever it returns.
 */
package com.anvorax.identity;
