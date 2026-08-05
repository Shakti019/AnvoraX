package com.anvorax.chat.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

public record SendMessageRequest(@Size(max = 4000) String text, List<String> mediaKeys, String replyToMessageId) {
}
