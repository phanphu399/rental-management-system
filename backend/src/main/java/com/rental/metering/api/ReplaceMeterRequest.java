package com.rental.metering.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.rental.metering.domain.ReadingSource;

/**
 * Replace-meter payload (spec sections 9/19, ADR-0008). One transaction: the
 * mandatory closing reading (FINAL) on the old meter, retire the old meter,
 * create the new ACTIVE meter, optionally record its opening reading. The new
 * meter starts a fresh monotonic sequence (0 is a valid first value).
 */
public record ReplaceMeterRequest(
        @NotNull LocalDate closingReadingDate,
        @NotNull BigDecimal closingReadingValue,
        @NotNull ReadingSource closingReadingSource,
        @NotBlank String newSerialNumber,
        @NotNull LocalDate newInstalledAt,
        BigDecimal initialReadingValue,
        LocalDate initialReadingDate,
        ReadingSource initialReadingSource) {
}
