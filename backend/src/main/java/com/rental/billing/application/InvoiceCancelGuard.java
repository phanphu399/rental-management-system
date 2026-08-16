package com.rental.billing.application;

/**
 * Phase 6 seam (dependency inversion): lets the billing module block
 * cancellation of an invoice that still has live payment allocations without a
 * compile-time dependency on the payment module. Implemented by
 * {@code payment.application.PaymentAllocationCancelGuard}. The invoice row is
 * locked FOR UPDATE by the caller before this guard runs, closing the
 * payment/cancel race.
 */
public interface InvoiceCancelGuard {

    /** Throws InvoiceHasAllocationsException when the invoice has live (RECORDED) allocations. */
    void assertNoLiveAllocations(long invoiceId);
}