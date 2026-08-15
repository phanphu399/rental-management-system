package com.rental.metering.api;

import java.math.BigDecimal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Correct-reading payload (spec sections 9/19, ADR-0008). Only FINAL readings
 * may be corrected; the reason is mandatory. The original value is preserved in
 * an append-only meter_reading_correction record.
 */
public record CorrectMeterReadingRequest(
        @NotNull BigDecimal correctedValue,
        @NotBlank String reason) {
}
