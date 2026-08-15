package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterTypeConflictException extends ApiException {

    public MeterTypeConflictException() {
        super(HttpStatus.CONFLICT, "METER_TYPE_CONFLICT",
                "The room already has an active meter of this type");
    }
}
