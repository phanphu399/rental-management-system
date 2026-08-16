package com.rental.payment.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.rental.billing.domain.Invoice;
import com.rental.common.error.PaymentExceedsOutstandingException;

/**
 * Deterministic oldest-debt-first waterfall allocation (approved Phase 6
 * decisions). Ordering: dueDate ascending, then billingPeriod ascending, then
 * invoiceId ascending as a deterministic tie-breaker. Pure function over the
 * already-locked candidate invoices; outstanding is read from their current
 * paid_amount. If the amount exceeds the total outstanding of the candidate
 * set, PAYMENT_EXCEEDS_OUTSTANDING is thrown (no spill, no credit).
 */
public final class PaymentWaterfall {

    public record Allocation(Long invoiceId, BigDecimal amount) {
    }

    private PaymentWaterfall() {
    }

    public static List<Allocation> allocate(BigDecimal amount, List<Invoice> candidates) {
        List<Invoice> sorted = candidates.stream()
                .sorted(Comparator.comparing(Invoice::getDueDate)
                        .thenComparing(Invoice::getBillingPeriod)
                        .thenComparing(Invoice::getId))
                .toList();
        BigDecimal remainder = amount;
        List<Allocation> allocations = new ArrayList<>();
        for (Invoice invoice : sorted) {
            if (remainder.signum() == 0) {
                break;
            }
            BigDecimal outstanding = invoice.getTotal().subtract(invoice.getPaidAmount());
            if (outstanding.signum() <= 0) {
                continue;
            }
            BigDecimal take = remainder.min(outstanding);
            allocations.add(new Allocation(invoice.getId(), take));
            remainder = remainder.subtract(take);
        }
        if (remainder.signum() > 0) {
            throw new PaymentExceedsOutstandingException();
        }
        return allocations;
    }
}