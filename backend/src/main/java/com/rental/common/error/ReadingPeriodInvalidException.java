package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class ReadingPeriodInvalidException extends ApiException {

    public ReadingPeriodInvalidException() {
        super(HttpStatus.BAD_REQUEST, "READING_PERIOD_INVALID",
                "Reading date is outside the valid window for the billing period");
    }
}
