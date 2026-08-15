package com.rental.room.api;

import java.math.BigDecimal;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.rental.room.domain.RoomType;

/**
 * Create-room payload (approved Phase 2 decisions). basePrice is transported
 * as a string (spec section 10, no JS floats) and must be a non-negative
 * decimal with at most 2 fraction digits. area is optional but must be > 0.
 */
public record CreateRoomRequest(
        @NotBlank @Size(max = 50) String roomCode,
        @NotNull @Min(0) @Max(200) Integer floor,
        @NotNull RoomType roomType,
        @Positive BigDecimal area,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String basePrice,
        boolean hasWater,
        boolean hasElectricity,
        boolean hasInternet) {
}
