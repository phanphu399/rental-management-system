package com.rental.billing.api;

import com.rental.billing.domain.InvoiceLineType;

/**
 * Invoice line-item read model. amount is the final billed amount (rounded to
 * the nearest 1,000 VND); rawAmount is the exact pre-round value. Utility lines
 * carry the exact reading/rate snapshots for reconciliation.
 */
public record InvoiceLineItemResponse(Long id, InvoiceLineType type, String description, String quantity,
        String unit, String unitPrice, String rawAmount, String amount, Long sourceMeterReadingId,
        Long sourceUtilityRateId, Long sourceMaintenanceRequestId) {
}
