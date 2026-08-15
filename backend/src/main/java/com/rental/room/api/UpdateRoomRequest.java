package com.rental.room.api;

import java.math.BigDecimal;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.rental.room.domain.RoomStatus;
import com.rental.room.domain.RoomType;

/**
 * Update-room payload (full replace). roomStatus is optional: when provided it
 * drives a manual ACTIVE/MAINTENANCE/RETIRED transition; when null the current
 * status is kept.
 */
public record UpdateRoomRequest(
        @NotBlank @Size(max = 50) String roomCode,
        @NotNull @Min(0) @Max(200) Integer floor,
        @NotNull RoomType roomType,
        @Positive BigDecimal area,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String basePrice,
        boolean hasWater,
        boolean hasElectricity,
        boolean hasInternet,
        RoomStatus roomStatus) {
}
