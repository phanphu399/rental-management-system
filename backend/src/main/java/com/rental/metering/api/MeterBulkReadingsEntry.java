package com.rental.metering.api;

import com.rental.metering.domain.MeterReadingStatus;
import com.rental.metering.domain.MeterType;

/**
 * One row of the bulk monthly reading entry grid: a driver meter of a room with
 * the immediately preceding reading (for monotonic validation context) and, if
 * already recorded for the target period, the existing DRAFT/FINAL reading.
 * Numeric values are serialized as strings (spec section 10).
 */
public record MeterBulkReadingsEntry(Long meterId, Long roomId, String roomCode, int floor, String roomType,
        MeterType meterType, String serialNumber, String billingPeriod, String lastReadingValue,
        String lastReadingPeriod, Long readingId, String currentValue, MeterReadingStatus status) {
}