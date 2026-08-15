package com.rental.building.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Create-building payload (approved Phase 2 decisions). Ownership is always set server-side. */
public record CreateBuildingRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String addressLine1,
        @NotBlank @Size(max = 100) String ward,
        @NotBlank @Size(max = 100) String district,
        @NotBlank @Size(max = 100) String city) {
}
