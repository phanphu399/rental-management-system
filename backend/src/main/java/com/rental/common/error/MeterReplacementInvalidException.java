package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterReplacementInvalidException extends ApiException {

    public MeterReplacementInvalidException() {
        super(HttpStatus.CONFLICT, "METER_REPLACEMENT_INVALID", "Meter replacement is not valid");
    }
}
