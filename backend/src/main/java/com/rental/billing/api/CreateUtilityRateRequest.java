package com.rental.billing.api;

import java.time.YearMonth;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import com.rental.metering.domain.MeterType;

/**
 * Create a per-building utility rate (decision 3). Rates are append-only: a
 * new effectiveFrom starts a new version and later rate changes never mutate
 * historical invoices. effectiveFrom is a calendar month ("yyyy-MM").
 */
public record CreateUtilityRateRequest(
        @NotNull Long buildingId,
        @NotNull MeterType meterType,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$") String rate,
        @NotNull @JsonFormat(pattern = "yyyy-MM") YearMonth effectiveFrom) {
}
