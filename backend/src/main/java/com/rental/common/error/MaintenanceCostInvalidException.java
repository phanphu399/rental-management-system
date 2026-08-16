package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceCostInvalidException extends ApiException {

    public MaintenanceCostInvalidException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "MAINTENANCE_COST_INVALID", detail);
    }
}