package com.rental.notification.email;

public record EmailGeneric(
        String subject,
        String body,
        String recipientName,
        String recipientEmail
) {
}
