package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ClosingReadingRequiredException extends ApiException {

    public ClosingReadingRequiredException() {
        super(HttpStatus.BAD_REQUEST, "CLOSING_READING_REQUIRED",
                "A closing reading is required before replacing the meter");
    }
}
