package com.rental.billing.api;

import java.time.YearMonth;
import java.util.List;

/**
 * Batch generation result (decision 12). generated lists created invoices;
 * skipped lists contracts that already have a non-cancelled invoice for the
 * period; failed lists contracts that could not be billed (missing FINAL
 * reading / rate -> BILLING_DATA_INCOMPLETE). Re-running the same period
 * yields all-skipped (idempotent).
 */
public record GenerateInvoicesResponse(YearMonth billingPeriod, List<InvoiceSummary> generated,
        List<SkipEntry> skipped, List<FailEntry> failed) {

    public record InvoiceSummary(Long id, Long contractId, Long roomId, YearMonth billingPeriod, String total) {
    }

    public record SkipEntry(Long contractId, Long roomId, String reason) {
    }

    public record FailEntry(Long contractId, Long roomId, String code, String message) {
    }
}
