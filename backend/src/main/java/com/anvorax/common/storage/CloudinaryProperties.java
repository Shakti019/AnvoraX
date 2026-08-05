package com.anvorax.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "anvorax.storage.cloudinary")
public record CloudinaryProperties(String cloudName, String apiKey, String apiSecret) {
}