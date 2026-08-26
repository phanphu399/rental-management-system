package com.rental.maintenance.api;

public record MaintenancePdfData(
        String requestId,
        String category,
        String categoryLabel,
        String priority,
        String priorityLabel,
        String description,
        String status,
        String statusLabel,
        String cost,
        String costVnd,
        String costInWords,
        boolean chargeToTenant,
        String chargeToTenantLabel,
        String statusReason,
        String resolvedAt,
        String createdAt,
        String buildingName,
        String buildingAddress,
        String buildingWard,
        String buildingDistrict,
        String buildingCity,
        String roomCode,
        int floor,
        String roomType,
        String submitterName,
        String submitterPhone,
        String submitterEmail,
        String assignedToName,
        String assignedToEmail
) {
}
