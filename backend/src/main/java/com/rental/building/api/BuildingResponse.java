package com.rental.building.api;

import java.time.Instant;
import com.rental.building.domain.BuildingStatus;

/** Building read model. Never exposes internal entity details. */
public record BuildingResponse(Long id, String name, String addressLine1, String ward, String district,
        String city, BuildingStatus status, Long ownerId, long roomCount, long occupiedCount,
        Instant createdAt, Instant updatedAt) {
}