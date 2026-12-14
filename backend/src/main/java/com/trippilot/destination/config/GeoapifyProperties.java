package com.trippilot.destination.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "geoapify.api")
public record GeoapifyProperties(
		String baseUrl,
        String key
	) {

}
