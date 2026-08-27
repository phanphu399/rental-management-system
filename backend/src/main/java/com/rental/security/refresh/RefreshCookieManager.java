package com.rental.security.refresh;

import java.time.Duration;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import com.rental.security.config.RefreshCookieProperties;

/**
 * Builds, reads and clears the HttpOnly refresh-token cookie (Design B).
 * Supports multi-account login by using per-user cookie names:
 * {@code refresh_token_{userId}} instead of a single {@code refresh_token}.
 * Flags are pinned: HttpOnly, SameSite=Strict, restricted Path and Max-Age;
 * Secure follows configuration (true in production).
 */
@Component
public class RefreshCookieManager {

    private final RefreshCookieProperties properties;

    public RefreshCookieManager(RefreshCookieProperties properties) {
        this.properties = properties;
    }

    private String cookieNameForUser(Long userId) {
        if (userId == null) {
            return properties.getName();
        }
        return properties.getName() + "_" + userId;
    }

    public ResponseCookie createCookie(String rawToken, Long userId) {
        return ResponseCookie.from(cookieNameForUser(userId), rawToken)
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite("Strict")
                .path(properties.getPath())
                .maxAge(properties.getMaxAge())
                .build();
    }

    /** Clears the cookie regardless of its current value (e.g., logout). */
    public ResponseCookie clearCookie(Long userId) {
        return ResponseCookie.from(cookieNameForUser(userId), "")
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite("Strict")
                .path(properties.getPath())
                .maxAge(Duration.ZERO)
                .build();
    }

    /** Returns the raw refresh token carried by the request cookie, if present. */
    public String readCookie(HttpServletRequest request, Long userId) {
        String targetName = cookieNameForUser(userId);
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (targetName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
