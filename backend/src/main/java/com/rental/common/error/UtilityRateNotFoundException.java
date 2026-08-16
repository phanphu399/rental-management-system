package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class UtilityRateNotFoundException extends ApiException {

    public UtilityRateNotFoundException() {
        super(HttpStatus.NOT_FOUND, "UTILITY_RATE_NOT_FOUND", "Utility rate not found");
    }
}
