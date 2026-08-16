package com.rental.maintenance.api;

import java.time.LocalDate;
import java.time.Instant;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenancePriority;
import com.rental.maintenance.domain.MaintenanceStatus;

/**
 * Maintenance request read model (spec section 19). cost is a whole-VND string;
 * createdBy is the acting user, submittedByTenantId the originating tenant
 * (null for landlord-created requests).
 */
public record MaintenanceRequestResponse(Long id, Long roomId, Long submittedByTenantId,
        MaintenanceCategory category, MaintenancePriority priority, MaintenanceStatus status, String description,
        Long assignedTo, String cost, boolean chargeToTenant, String statusReason, LocalDate resolvedAt,
        Long createdBy, Instant createdAt, Instant updatedAt) {
}