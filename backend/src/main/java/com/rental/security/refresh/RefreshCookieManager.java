package com.rental.security.refresh;

import java.time.Duration;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import com.rental.security.config.RefreshCookieProperties;

/**
 * Builds, reads and clears the HttpOnly refresh-token cookie (Design B).
 * Flags are pinned: HttpOnly, SameSite=Strict, restricted Path and Max-Age;
 * Secure follows configuration (true in production).
 */
@Component
public class RefreshCookieManager {

    private final RefreshCookieProperties properties;

    public RefreshCookieManager(RefreshCookieProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie createCookie(String rawToken) {
        return ResponseCookie.from(properties.getName(), rawToken)
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite("Strict")
                .path(properties.getPath())
                .maxAge(properties.getMaxAge())
                .build();
    }

    /** Clears the cookie regardless of its current value (e.g., logout). */
    public ResponseCookie clearCookie() {
        return ResponseCookie.from(properties.getName(), "")
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite("Strict")
                .path(properties.getPath())
                .maxAge(Duration.ZERO)
                .build();
    }

    /** Returns the raw refresh token carried by the request cookie, if present. */
    public String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.getName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
