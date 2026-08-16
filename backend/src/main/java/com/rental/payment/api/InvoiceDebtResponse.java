package com.rental.payment.api;

import java.time.YearMonth;
import java.time.LocalDate;
import com.rental.billing.domain.InvoiceStatus;

/**
 * Per-invoice debt (approved Phase 6 decisions). Debt is derived
 * (total - paid_amount), never stored; overdue is derived on read
 * (payable status, dueDate before today, outstanding > 0). Money is string VND.
 */
public record InvoiceDebtResponse(Long invoiceId, Long contractId, YearMonth billingPeriod, LocalDate dueDate,
        InvoiceStatus status, String total, String paid, String outstanding, boolean overdue) {
}