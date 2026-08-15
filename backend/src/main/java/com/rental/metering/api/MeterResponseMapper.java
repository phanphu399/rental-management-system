package com.rental.metering.api;

import com.rental.metering.domain.Meter;

/** Shared Meter -> MeterResponse mapping (avoided duplicating service internals). */
public final class MeterResponseMapper {

    private MeterResponseMapper() {
    }

    public static MeterResponse toResponse(Meter meter) {
        return new MeterResponse(meter.getId(), meter.getRoomId(), meter.getMeterType(), meter.getSerialNumber(),
                meter.getInstalledAt(), meter.getRemovedAt(), meter.getStatus(), meter.getCreatedAt(),
                meter.getUpdatedAt());
    }
}
