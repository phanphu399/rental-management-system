package com.rental.notification.domain;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Composes notification drafts for the four approved trigger events (decisions
 * 6/7; spec section 31) without coupling the notification domain to billing,
 * payment, or maintenance entities. Amounts are rendered as whole VND.
 */
public final class NotificationFactory {

    public static final String REF_INVOICE = "INVOICE";
    public static final String REF_PAYMENT = "PAYMENT";
    public static final String REF_MAINTENANCE = "MAINTENANCE_REQUEST";

    private NotificationFactory() {
    }

    public static NotificationDraft invoiceIssued(Long recipientUserId, Long recipientTenantId,
            YearMonth billingPeriod, BigDecimal amount, String roomCode, Long invoiceId) {
        return new NotificationDraft(recipientUserId, recipientTenantId, NotificationType.INVOICE_ISSUED,
                "Invoice issued",
                "An invoice for " + billingPeriod + " of " + vnd(amount)
                        + " has been issued for room " + roomCode + ".",
                REF_INVOICE, invoiceId);
    }

    public static NotificationDraft paymentReceived(Long recipientUserId, Long recipientTenantId,
            YearMonth billingPeriod, BigDecimal amount, String roomCode, Long paymentId) {
        return new NotificationDraft(recipientUserId, recipientTenantId, NotificationType.PAYMENT_RECEIVED,
                "Payment received",
                "Payment of " + vnd(amount) + " for the " + billingPeriod
                        + " invoice of room " + roomCode + " has been recorded.",
                REF_PAYMENT, paymentId);
    }

    public static NotificationDraft maintenanceStatus(Long recipientUserId, Long recipientTenantId,
            String roomCode, String statusLabel, Long requestId) {
        return new NotificationDraft(recipientUserId, recipientTenantId, NotificationType.MAINTENANCE_STATUS,
                "Maintenance update",
                "Maintenance for room " + roomCode + " is now " + statusLabel + ".",
                REF_MAINTENANCE, requestId);
    }

    public static String vnd(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString() + " VND";
    }
}