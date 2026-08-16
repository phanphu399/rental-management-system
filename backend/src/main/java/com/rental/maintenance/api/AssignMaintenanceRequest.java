package com.rental.maintenance.api;

/** Assign-transition payload (optional): defaults to the acting landlord. */
public record AssignMaintenanceRequest(Long assignedTo) {
}