package com.anvorax.engagement.dto;

import jakarta.validation.constraints.Size;

public record BookmarkRequest(@Size(max = 60) String collectionName) {
}
