package com.rental.user.api;

/**
 * Public auth response on login and refresh. The refresh token is deliberately
 * absent: it is only carried in an HttpOnly cookie (Design B).
 */
public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, MeResponse user) {
}
