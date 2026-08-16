package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class MaintenanceReasonRequiredException extends ApiException {

    public MaintenanceReasonRequiredException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "MAINTENANCE_REASON_REQUIRED",
                "A reason is required to reject or cancel a maintenance request");
    }
}