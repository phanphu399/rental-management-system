package com.rental.metering.api;

import java.time.Instant;
import java.time.LocalDate;
import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;

/**
 * Meter read model (spec sections 9/19, ADR-0008). Meters are always scoped to
 * a validated, owned room; tenant access is read-only through own contracts.
 */
public record MeterResponse(Long id, Long roomId, MeterType meterType, String serialNumber,
        LocalDate installedAt, LocalDate removedAt, MeterStatus status, Instant createdAt, Instant updatedAt) {
}
