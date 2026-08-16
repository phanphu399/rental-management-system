package com.rental.maintenance.domain;

/** Maintenance request category (approved Phase 7 decision 3; spec section 19). */
public enum MaintenanceCategory {
    ELECTRICAL,
    PLUMBING,
    AIR_CONDITIONING,
    APPLIANCE,
    STRUCTURAL,
    OTHER
}