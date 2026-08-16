package com.rental.billing.api;

import java.time.Instant;
import java.time.YearMonth;
import com.rental.metering.domain.MeterType;

/**
 * Utility rate read model. rate is a money string; effectiveFrom is "yyyy-MM".
 */
public record UtilityRateResponse(Long id, Long buildingId, MeterType meterType, String rate,
        YearMonth effectiveFrom, Long createdBy, Instant createdAt) {
}
