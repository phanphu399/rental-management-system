package com.rental.security.config;

import java.time.Duration;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Refresh-token cookie settings (Design B): the opaque refresh token is only
 * carried in an HttpOnly cookie, never in the JSON body or client storage.
 * In production set the name to {@code __Secure-refresh_token} and
 * {@code secure=true}; the {@code __Secure-} prefix is only honoured over HTTPS.
 */
@Component
@ConfigurationProperties(prefix = "app.security.refresh-cookie")
public class RefreshCookieProperties {

    private String name = "refresh_token";
    private boolean secure = false;
    private String path = "/api/v1/auth";
    private Duration maxAge = Duration.ofDays(30);

    @PostConstruct
    public void validate() {
        if (name.isBlank()) {
            throw new IllegalStateException("Refresh cookie name must not be blank.");
        }
        if (name.startsWith("__Secure-") && !secure) {
            throw new IllegalStateException(
                    "Refresh cookie name '" + name + "' requires secure=true (the __Secure- prefix is HTTPS-only).");
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isSecure() {
        return secure;
    }

    public void setSecure(boolean secure) {
        this.secure = secure;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Duration getMaxAge() {
        return maxAge;
    }

    public void setMaxAge(Duration maxAge) {
        this.maxAge = maxAge;
    }
}
