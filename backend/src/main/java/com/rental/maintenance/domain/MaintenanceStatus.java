package com.rental.maintenance.domain;

/**
 * Maintenance request lifecycle (approved Phase 7 decision 3; spec section 13).
 * SUBMITTED -> ASSIGNED -> IN_PROGRESS -> COMPLETED; REJECTED/CANCELLED (with a
 * reason) may come from any non-terminal state. COMPLETED / REJECTED / CANCELLED
 * are terminal.
 */
public enum MaintenanceStatus {
    SUBMITTED,
    ASSIGNED,
    IN_PROGRESS,
    COMPLETED,
    REJECTED,
    CANCELLED
}