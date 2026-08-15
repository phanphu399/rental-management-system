package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class DuplicateFinalReadingException extends ApiException {

    public DuplicateFinalReadingException() {
        super(HttpStatus.CONFLICT, "DUPLICATE_FINAL_READING",
                "A reading already exists for this meter and billing period");
    }
}
