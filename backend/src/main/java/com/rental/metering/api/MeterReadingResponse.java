package com.rental.metering.api;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import com.rental.metering.domain.MeterReadingStatus;
import com.rental.metering.domain.ReadingSource;

/**
 * Reading read model (spec sections 9/19, ADR-0008). Money-style numeric values
 * are serialized as strings (spec section 10); consumption = value -
 * previousValue. Corrections are included for single-reading reads and omitted
 * (empty) in list responses to avoid N+1 queries; the corrections endpoint
 * serves the full ledger.
 */
public record MeterReadingResponse(Long id, Long meterId, LocalDate readingDate, YearMonth billingPeriod,
        String value, String previousValue, String consumption, ReadingSource source, MeterReadingStatus status,
        boolean eligibleForBilling, String note, Long recordedBy, Instant createdAt, Instant updatedAt,
        List<CorrectionResponse> corrections) {

    public record CorrectionResponse(Long id, String originalValue, String correctedValue, String reason,
            Long correctedBy, Instant createdAt) {
    }
}
