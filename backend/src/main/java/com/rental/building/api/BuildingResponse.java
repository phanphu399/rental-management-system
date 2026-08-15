package com.rental.building.api;

import java.time.Instant;
import com.rental.building.domain.BuildingStatus;

/** Building read model. Never exposes internal entity details. */
public record BuildingResponse(Long id, String name, String addressLine1, String ward, String district,
        String city, BuildingStatus status, Long ownerId, Instant createdAt, Instant updatedAt) {
}
