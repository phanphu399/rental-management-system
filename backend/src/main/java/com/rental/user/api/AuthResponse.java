package com.rental.user.api;

/** Token pair returned on login and refresh. */
public record AuthResponse(String accessToken, String refreshToken, String tokenType,
        long expiresInSeconds, MeResponse user) {
}
