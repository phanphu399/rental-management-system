package com.rental.notification.domain;

/**
 * A pending notification describing who receives an event, what it says, and
 * what it references. Created by {@link NotificationFactory} (notification
 * domain stays decoupled from billing/payment/maintenance entities) and
 * persisted by NotificationService inside the caller's transaction.
 *
 * @param recipientUserId   inbox user, never null
 * @param recipientTenantId nullable provenance for tenant-scoped events
 * @param type              one of the four trigger events
 * @param title             short headline
 * @param body              human-readable body
 * @param refType           ref_type column (e.g. "INVOICE")
 * @param refId             id of the originating record
 */
public record NotificationDraft(Long recipientUserId, Long recipientTenantId, NotificationType type,
        String title, String body, String refType, Long refId) {
}