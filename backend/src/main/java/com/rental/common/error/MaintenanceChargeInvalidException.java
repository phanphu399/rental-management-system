package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceChargeInvalidException extends ApiException {

    public MaintenanceChargeInvalidException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "MAINTENANCE_CHARGE_INVALID", detail);
    }
}