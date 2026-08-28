package com.rental.billing.api;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import com.rental.billing.domain.InvoiceStatus;

/**
 * Invoice read model (spec section 10). Money fields are strings; line items
 * are included for single-invoice reads and empty in list responses to avoid
 * N+1 queries. subtotal/total are stored snapshots derived from line items;
 * paid is the Phase 6 payment counter and outstanding = total - paid (derived,
 * never stored).
 */
public record InvoiceResponse(Long id, Long contractId, Long roomId, Long buildingId, String buildingName,
        String buildingAddress, String roomCode, YearMonth billingPeriod, LocalDate issueDate, LocalDate dueDate,
        InvoiceStatus status, String subtotal, String total, String paid, String outstanding,
        Instant finalizedAt, Instant cancelledAt, String cancellationReason, List<InvoiceLineItemResponse> lineItems,
        Instant createdAt, Instant updatedAt) {
}
