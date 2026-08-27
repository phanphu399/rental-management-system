package com.rental.notification.email;

public record EmailMaintenanceCreated(
        Long requestId,
        String roomCode,
        String buildingName,
        String category,
        String priority,
        String description,
        String landlordName,
        String recipientEmail
) {
}
