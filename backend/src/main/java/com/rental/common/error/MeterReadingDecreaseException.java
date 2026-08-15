package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterReadingDecreaseException extends ApiException {

    public MeterReadingDecreaseException() {
        super(HttpStatus.CONFLICT, "METER_READING_DECREASE",
                "Reading value must not be lower than the previous value on the same meter");
    }
}
