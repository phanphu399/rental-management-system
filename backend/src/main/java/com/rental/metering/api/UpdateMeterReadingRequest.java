package com.rental.metering.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.rental.metering.domain.ReadingSource;

/**
 * Update-reading payload for a DRAFT reading (spec sections 9/19, ADR-0008).
 * The previous_value snapshot is preserved; only the fields below are mutable.
 */
public record UpdateMeterReadingRequest(
        @NotNull LocalDate readingDate,
        @NotNull @JsonFormat(pattern = "yyyy-MM") YearMonth billingPeriod,
        @NotNull BigDecimal value,
        @NotNull ReadingSource source,
        String note) {
}
