package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MeterSerialAlreadyUsedException extends ApiException {

    public MeterSerialAlreadyUsedException() {
        super(HttpStatus.CONFLICT, "METER_SERIAL_ALREADY_USED", "A meter with this serial number already exists");
    }
}
