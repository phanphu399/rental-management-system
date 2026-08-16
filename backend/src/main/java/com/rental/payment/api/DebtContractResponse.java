package com.rental.payment.api;

import java.util.List;

/**
 * Aggregate debt for one contract (approved Phase 6 decisions). Debt is
 * contract/invoice scoped: a shared contract is never divided between tenants.
 * Money fields are strings; overdueAmount is the sum of outstanding on overdue
 * invoices (derived on read).
 */
public record DebtContractResponse(Long contractId, String totalOutstanding, String overdueAmount,
        List<InvoiceDebtResponse> invoices) {
}