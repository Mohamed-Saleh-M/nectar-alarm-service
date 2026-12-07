package com.nectar.alarm.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security configuration properties bound from environment variables ({@code APP_SECURITY_API_KEY}).
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(String apiKey) {
}
