package com.rental.maintenance.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenancePriority;

/**
 * Create-request payload (spec section 19, approved Phase 7 decisions).
 * submittedByTenantId is optional and LANDLORD-only provenance when a landlord
 * opens the request on behalf of a tenant; a TENANT caller's identity is always
 * derived server-side and the field is ignored.
 */
public record CreateMaintenanceRequest(
        @NotNull Long roomId,
        @NotNull MaintenanceCategory category,
        @NotNull MaintenancePriority priority,
        @NotBlank @Size(max = 2000) String description,
        Long submittedByTenantId) {
}