package com.rental.payment.domain;

/**
 * Payment lifecycle (approved Phase 6 decisions). Intentionally minimal:
 * gateway states (PENDING/SUCCESS/FAILED/REFUNDED) belong to a later phase
 * behind the PaymentProcessor port. RECORDED means money accepted and fully
 * allocated; REVERSED is an explicit, audited reversal that preserves the
 * original payment and allocation rows.
 */
public enum PaymentStatus {
    RECORDED, REVERSED
}