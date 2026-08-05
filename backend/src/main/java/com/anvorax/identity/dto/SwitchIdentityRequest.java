package com.anvorax.identity.dto;

import com.anvorax.identity.model.IdentityMode;
import jakarta.validation.constraints.NotNull;

public record SwitchIdentityRequest(@NotNull(message = "Mode is required") IdentityMode mode) {
}
