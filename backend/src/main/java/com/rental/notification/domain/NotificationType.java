package com.rental.notification.domain;

/**
 * In-app notification types (approved Phase 7 decisions; spec section 31).
 * Exactly four trigger events, all emitted inside the same transaction as the
 * business action. Notifications are delivered only to users (the inbox is
 * recipient_user_id); offline tenants without a User account get none.
 */
public enum NotificationType {
    INVOICE_ISSUED,
    PAYMENT_RECEIVED,
    MAINTENANCE_STATUS
}