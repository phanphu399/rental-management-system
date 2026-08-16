package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceRequestNotFoundException extends ApiException {

    public MaintenanceRequestNotFoundException() {
        super(HttpStatus.NOT_FOUND, "MAINTENANCE_REQUEST_NOT_FOUND", "Maintenance request not found");
    }
}