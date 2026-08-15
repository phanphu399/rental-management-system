package com.rental.metering.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.rental.metering.domain.ReadingSource;

/**
 * Create-reading payload (spec sections 9/19, ADR-0008). value is the
 * cumulative counter (never a consumption); consumption = value - previousValue.
 * billingPeriod is a YearMonth serialized as "yyyy-MM". The reading_date window
 * (>= billing_period, <= billing_period + 2 months) is enforced by the service
 * and the DB CHECK.
 */
public record CreateMeterReadingRequest(
        @NotNull LocalDate readingDate,
        @NotNull @JsonFormat(pattern = "yyyy-MM") YearMonth billingPeriod,
        @NotNull BigDecimal value,
        @NotNull ReadingSource source,
        String note) {
}
