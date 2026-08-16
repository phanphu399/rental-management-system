package com.rental.billing.api;

import java.time.YearMonth;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

/**
 * Idempotent monthly generation request (decision 1/12). billingPeriod is
 * "yyyy-MM"; buildingId is an optional scope filter. Never trust any id in the
 * body for authorization -- ownership is resolved server-side.
 */
public record GenerateInvoicesRequest(
        @NotNull @JsonFormat(pattern = "yyyy-MM") YearMonth billingPeriod,
        Long buildingId) {
}
