package com.rental.metering.domain;

/**
 * How a reading value was obtained (spec sections 9/19, ADR-0008). Corrections
 * are NOT a source: they are represented by meter_reading_correction records.
 */
public enum ReadingSource {
    MANUAL,
    IMPORTED,
    ESTIMATED
}
