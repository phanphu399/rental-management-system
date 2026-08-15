package com.rental.metering.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.rental.metering.domain.MeterType;
import com.rental.metering.domain.ReadingSource;

/**
 * Create-meter payload (spec sections 9/19, ADR-0008). An optional initial
 * reading may be recorded with the meter; if initialReadingValue is absent no
 * initial reading is created, and any supplied source defaults to MANUAL and
 * date to installedAt. Serial numbers are normalized (trimmed/uppercased).
 */
public record CreateMeterRequest(
        @NotNull Long roomId,
        @NotNull MeterType meterType,
        @NotBlank String serialNumber,
        @NotNull LocalDate installedAt,
        BigDecimal initialReadingValue,
        LocalDate initialReadingDate,
        ReadingSource initialReadingSource) {
}
