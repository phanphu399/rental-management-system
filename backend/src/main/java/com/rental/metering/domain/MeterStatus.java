package com.rental.metering.domain;

/**
 * Meter lifecycle (spec sections 9/19, ADR-0008). A meter is either installed
 * (ACTIVE) or retired via replacement (RETIRED). No re-activation in V1.
 */
public enum MeterStatus {
    ACTIVE,
    RETIRED
}
