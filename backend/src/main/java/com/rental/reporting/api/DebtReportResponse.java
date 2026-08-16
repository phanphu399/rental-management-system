package com.rental.reporting.api;

/**
 * Debt read-model row per building (approved Phase 8 / ADR-0011). Derived from
 * the authoritative DebtService formula: outstanding = total - paidAmount for
 * status ISSUED/PARTIALLY_PAID/PAID (PAID contributes zero outstanding,
 * CANCELLED excluded). overdue = dueDate < current UTC date AND outstanding >
 * 0. Money values are strings over HTTP.
 */
public record DebtReportResponse(Long buildingId, String totalOutstanding, String overdueAmount,
        long invoiceCount, long overdueInvoiceCount) {
}