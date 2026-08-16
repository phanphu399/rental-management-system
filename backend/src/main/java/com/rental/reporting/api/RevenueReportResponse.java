package com.rental.reporting.api;

import java.time.YearMonth;

/**
 * Revenue read-model row (approved Phase 8 / ADR-0011). Accrual-based:
 * {@code totalInvoiced} is the sum of invoice totals bucketed by billingPeriod
 * for status ISSUED/PARTIALLY_PAID/PAID (DRAFT and CANCELLED excluded).
 * {@code totalCollected} is a separate KPI derived from RECORDED payment
 * allocations and is never presented as revenue. Money values are strings over
 * HTTP; no client-side floating point.
 */
public record RevenueReportResponse(YearMonth billingPeriod, String totalInvoiced, String totalCollected) {
}