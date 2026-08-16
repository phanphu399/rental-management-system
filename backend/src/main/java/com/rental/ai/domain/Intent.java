package com.rental.ai.domain;

/**
 * The closed whitelist of AI intents for V1 (spec section 26). New intents are
 * added as new catalog entries mapped to existing application read services;
 * nothing else may be added in Phase 9.
 */
public enum Intent {
    ROOM_DEBTORS,
    BUILDING_REVENUE,
    ROOM_CONSUMPTION,
    CONSUMPTION_ANOMALY,
    OCCUPANCY
}
