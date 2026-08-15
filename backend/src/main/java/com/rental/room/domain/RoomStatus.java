package com.rental.room.domain;

/**
 * Operational room status only (spec section 5/7, approved Phase 2 decision).
 * Occupancy (VACANT/OCCUPIED) is NEVER stored here -- it is derived from an
 * active Contract in Phase 3. RESERVED is likewise derived from a DRAFT
 * contract and is not a stored state.
 */
public enum RoomStatus {
    ACTIVE,
    MAINTENANCE,
    RETIRED
}
