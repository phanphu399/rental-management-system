package com.rental.metering.domain;

/**
 * Reading lifecycle (spec sections 9/19, ADR-0008). DRAFT is editable/deletable
 * in place; FINAL is immutable in place and may only change through an explicit
 * correction (append-only meter_reading_correction record).
 */
public enum MeterReadingStatus {
    DRAFT,
    FINAL
}
