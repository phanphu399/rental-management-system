package com.rental.payment.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import com.rental.payment.domain.PaymentMethod;
import com.rental.payment.domain.PaymentStatus;

/**
 * Payment read model (approved Phase 6 decisions). Money fields are strings.
 * allocations are the append-only audit ledger for this payment; live effect is
 * tracked on the invoice's paid/outstanding, not re-derived here.
 */
public record PaymentResponse(Long id, Long contractId, Long createdBy, String amount, PaymentMethod method,
        PaymentStatus status, String reference, String notes, LocalDate paymentDate,
        List<PaymentAllocationResponse> allocations, Instant reversedAt, String reversalReason, Instant createdAt,
        Instant updatedAt) {

    public record PaymentAllocationResponse(Long id, Long invoiceId, String amount) {
    }
}