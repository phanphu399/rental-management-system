package com.rental.billing.domain;

/**
 * Invoice lifecycle (approved Phase 5 decisions). V1 has no payment-driven
 * statuses (PAID/PARTIALLY_PAID are Phase 6); OVERDUE is derived on read
 * (ISSUED && dueDate &lt; today) and never stored.
 */
public enum InvoiceStatus {
    DRAFT, ISSUED, CANCELLED
}
