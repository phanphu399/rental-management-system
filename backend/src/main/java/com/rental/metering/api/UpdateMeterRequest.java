package com.rental.metering.api;

import jakarta.validation.constraints.NotBlank;

/** Update-meter payload; only the serial number is mutable in V1. */
public record UpdateMeterRequest(@NotBlank String serialNumber) {
}
