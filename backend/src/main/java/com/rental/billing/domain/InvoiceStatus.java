package com.rental.billing.domain;

/**
 * Invoice lifecycle (approved Phase 5 + Phase 6 decisions). Payment-driven
 * statuses (PARTIALLY_PAID/PAID) are Phase 6 and are recomputed from
 * (paid_amount, total) inside every allocation/reversal transaction; the DB
 * CHECK constraints in V15 keep the stored value provably consistent. OVERDUE
 * is derived on read (ISSUED/PARTIALLY_PAID && dueDate &lt; today && outstanding
 * > 0) and never stored.
 */
public enum InvoiceStatus {
    DRAFT, ISSUED, PARTIALLY_PAID, PAID, CANCELLED
}
