package dev.sanctum.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param open DEVELOPMENT ONLY: no sign-in at all
 */
@ConfigurationProperties(prefix = "sanctum.auth")
public record AuthProperties(boolean open) {
}
