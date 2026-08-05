package com.anvorax.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * Serves locally stored media. In production this is fronted by CloudFront and
 * this handler is unused.
 */
@Configuration
public class MediaResourceConfig implements WebMvcConfigurer {

	private final String storageRoot;

	public MediaResourceConfig(@Value("${anvorax.storage.local.root:./storage}") String storageRoot) {
		this.storageRoot = storageRoot;
	}

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		String location = Path.of(storageRoot).toAbsolutePath().normalize().toUri().toString();
		registry.addResourceHandler("/media/**")
				.addResourceLocations(location)
				.setCachePeriod(3600);
	}
}
