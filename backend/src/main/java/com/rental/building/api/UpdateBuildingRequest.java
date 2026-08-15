package com.rental.building.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.rental.building.domain.BuildingStatus;

/**
 * Update-building payload (full replace). status is optional: when provided it
 * drives a manual ACTIVE/RETIRED transition (approved Phase 2 decision); when
 * null the current status is kept.
 */
public record UpdateBuildingRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String addressLine1,
        @NotBlank @Size(max = 100) String ward,
        @NotBlank @Size(max = 100) String district,
        @NotBlank @Size(max = 100) String city,
        BuildingStatus status) {
}
