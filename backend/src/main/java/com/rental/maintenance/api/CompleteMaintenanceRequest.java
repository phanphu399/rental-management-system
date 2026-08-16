package com.rental.maintenance.api;

import com.rental.maintenance.domain.MaintenanceStatus;

/**
 * Complete-transition payload (approved Phase 7 decisions). cost is optional
 * whole VND; when chargeToTenant is true the cost must be present and positive.
 */
public record CompleteMaintenanceRequest(String cost, Boolean chargeToTenant) {

    public boolean charge() {
        return Boolean.TRUE.equals(chargeToTenant);
    }
}