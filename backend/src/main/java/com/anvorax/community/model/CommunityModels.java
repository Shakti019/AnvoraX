package com.anvorax.community.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class CommunityModels {

	private CommunityModels() {
	}

	public enum CommunityVisibility {
		PUBLIC,
		CLOSED,
		PRIVATE
	}

	public enum CommunityRole {
		OWNER,
		MODERATOR,
		MEMBER
	}

	public enum ChannelKind {
		TEXT,
		ANNOUNCEMENTS,
		VOICE
	}

	public record CreateCommunityRequest(@NotBlank @Size(max = 80) String name, @Size(max = 160) String description,
			@Size(max = 512) String avatarUrl, CommunityVisibility visibility) {
	}

	public record CreateChannelRequest(@NotBlank @Size(max = 80) String name, @Size(max = 160) String description,
			ChannelKind kind) {
	}

	public record CommunityResponse(UUID id, String slug, String name, String description, String avatarUrl,
			CommunityVisibility visibility, UUID ownerUserId, String ownerHandle, long memberCount, long channelCount,
			boolean member, CommunityRole role) {
	}

	public record ChannelResponse(UUID id, String slug, UUID communityId, String name, String description,
			ChannelKind kind, long memberCount, boolean member) {
	}

	public record MembershipResponse(UUID communityId, UUID memberUserId, CommunityRole role, boolean subscribed,
			boolean muted) {
	}

}