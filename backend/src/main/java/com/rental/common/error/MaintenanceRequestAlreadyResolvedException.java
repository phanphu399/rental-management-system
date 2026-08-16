package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceRequestAlreadyResolvedException extends ApiException {

    public MaintenanceRequestAlreadyResolvedException() {
        super(HttpStatus.CONFLICT, "MAINTENANCE_REQUEST_ALREADY_RESOLVED",
                "Maintenance request is already resolved");
    }
}