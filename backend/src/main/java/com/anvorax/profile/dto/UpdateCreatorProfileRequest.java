package com.anvorax.profile.dto;

import jakarta.validation.constraints.Size;

public record UpdateCreatorProfileRequest(
		@Size(max = 512) String bannerUrl,
		@Size(max = 100) String location,
		@Size(max = 512) String websiteUrl,
		@Size(max = 200) String tagline) {
}
