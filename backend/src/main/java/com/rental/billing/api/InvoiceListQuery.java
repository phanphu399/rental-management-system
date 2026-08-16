package com.rental.billing.api;

import java.time.YearMonth;
import com.rental.billing.domain.InvoiceStatus;

/**
 * Invoice list filters. All IDs are validated/authorized by the service before
 * use; billingPeriod is "yyyy-MM".
 */
public record InvoiceListQuery(YearMonth billingPeriod, InvoiceStatus status, Long buildingId, Long roomId,
        Long tenantId, Long contractId) {
}
