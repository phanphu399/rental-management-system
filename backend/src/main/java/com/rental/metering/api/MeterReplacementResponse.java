package com.rental.metering.api;

import com.rental.metering.domain.MeterStatus;
import com.rental.metering.domain.MeterType;

/**
 * Result of a meter replacement (spec sections 9/19, ADR-0008). Audited as
 * METER_REPLACE against the new meter id.
 */
public record MeterReplacementResponse(MeterResponse oldMeter, MeterResponse newMeter,
        MeterReadingResponse closingReading) {
}
