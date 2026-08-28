package com.rental.room.api;

import java.math.BigDecimal;
import java.time.Instant;
import com.rental.room.domain.RoomStatus;
import com.rental.room.domain.RoomType;

/**
 * Room read model. basePrice is serialized as a string (spec section 10);
 * occupied/currentTenantName are derived from the room's in-force
 * (non-terminated) contract on the current date, independent of RoomStatus.
 */
public record RoomResponse(Long id, Long buildingId, String roomCode, int floor, RoomType roomType,
        BigDecimal area, String basePrice, boolean hasWater, boolean hasElectricity, boolean hasInternet,
        RoomStatus status, boolean occupied, String currentTenantName, Instant createdAt, Instant updatedAt) {
}