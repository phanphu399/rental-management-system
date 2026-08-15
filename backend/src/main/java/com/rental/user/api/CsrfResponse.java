package com.rental.user.api;

/** Bootstrap CSRF token for the SPA double-submit pattern (GET /auth/csrf). */
public record CsrfResponse(String token) {
}
