package com.rental.payment.application;

import org.springframework.stereotype.Component;
import com.rental.billing.application.InvoiceCancelGuard;
import com.rental.common.error.InvoiceHasAllocationsException;
import com.rental.payment.infrastructure.PaymentAllocationRepository;

/**
 * Phase 6 implementation of the billing-side cancel guard. Queries the payment
 * ledger for LIVE (RECORDED) allocations; REVERSED payments do not block
 * cancellation because they restore the invoice balance to zero. The invoice
 * row is locked FOR UPDATE by the caller before this runs, closing the
 * payment/cancel race.
 */
@Component
public class InvoiceCancelGuardImpl implements InvoiceCancelGuard {

    private final PaymentAllocationRepository paymentAllocationRepository;

    public InvoiceCancelGuardImpl(PaymentAllocationRepository paymentAllocationRepository) {
        this.paymentAllocationRepository = paymentAllocationRepository;
    }

    @Override
    public void assertNoLiveAllocations(long invoiceId) {
        if (paymentAllocationRepository.existsLiveByInvoiceId(invoiceId)) {
            throw new InvoiceHasAllocationsException();
        }
    }
}