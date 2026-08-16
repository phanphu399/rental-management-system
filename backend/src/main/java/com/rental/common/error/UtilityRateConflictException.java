package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class UtilityRateConflictException extends ApiException {

    public UtilityRateConflictException(String message) {
        super(HttpStatus.CONFLICT, "UTILITY_RATE_CONFLICT", message);
    }
}
