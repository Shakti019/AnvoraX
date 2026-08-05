package com.anvorax.identity.dto;

import com.anvorax.identity.model.IdentityMode;
import com.anvorax.user.dto.PublicUserResponse;

/**
 * Both faces of the caller's own account, plus which one is currently active.
 * Only ever returned to the owner of the account.
 */
public record IdentityOverviewResponse(IdentityMode activeMode, PublicUserResponse publicIdentity,
		AnonymousIdentityResponse anonymousIdentity) {
}
