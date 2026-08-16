package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceStatusTransitionInvalidException extends ApiException {

    public MaintenanceStatusTransitionInvalidException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "MAINTENANCE_STATUS_TRANSITION_INVALID", detail);
    }
}