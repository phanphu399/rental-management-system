package com.rental.notification.email;

public record EmailMaintenanceStatusChanged(
        Long requestId,
        String roomCode,
        String buildingName,
        String oldStatus,
        String newStatus,
        String statusReason,
        String recipientName,
        String recipientEmail
) {
}
