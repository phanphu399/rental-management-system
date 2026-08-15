package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterHasReadingsException extends ApiException {

    public MeterHasReadingsException() {
        super(HttpStatus.CONFLICT, "METER_HAS_READINGS", "Meter has readings and cannot be removed");
    }
}
