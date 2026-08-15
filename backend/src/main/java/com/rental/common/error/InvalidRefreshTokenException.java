package com.rental.common.error;

import org.springframework.http.HttpStatus;

/** Invalid, expired or already-used refresh token (rotation/reuse rejection). */
public class InvalidRefreshTokenException extends ApiException {

    public InvalidRefreshTokenException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", "Invalid or expired refresh token");
    }
}
