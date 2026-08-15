package com.rental.user.application;

import com.rental.user.api.MeResponse;

/**
 * Internal result of login/refresh: the access token plus the new opaque
 * refresh token that the controller stores in an HttpOnly cookie. Not exposed
 * as JSON — the refresh token must never reach the client body.
 */
public record AuthSession(String accessToken, String refreshToken, String tokenType,
        long expiresInSeconds, MeResponse user) {
}
