package com.anvorax.profile.dto;

public record FollowStateResponse(boolean following, boolean subscribed, boolean closeFriend, long followerCount) {
}
