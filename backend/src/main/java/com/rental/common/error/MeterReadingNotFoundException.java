package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterReadingNotFoundException extends ApiException {

    public MeterReadingNotFoundException() {
        super(HttpStatus.NOT_FOUND, "METER_READING_NOT_FOUND", "Meter reading not found");
    }
}
