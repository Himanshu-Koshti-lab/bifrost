package dev.bifrost.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param open DEVELOPMENT ONLY: no sign-in at all
 */
@ConfigurationProperties(prefix = "bifrost.auth")
public record AuthProperties(boolean open) {
}
