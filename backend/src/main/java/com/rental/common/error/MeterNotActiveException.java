package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterNotActiveException extends ApiException {

    public MeterNotActiveException() {
        super(HttpStatus.CONFLICT, "METER_NOT_ACTIVE", "Meter is not active");
    }
}
