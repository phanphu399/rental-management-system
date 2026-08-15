package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterNotFoundException extends ApiException {

    public MeterNotFoundException() {
        super(HttpStatus.NOT_FOUND, "METER_NOT_FOUND", "Meter not found");
    }
}
