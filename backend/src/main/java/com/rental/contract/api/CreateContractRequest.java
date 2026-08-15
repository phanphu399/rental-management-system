package com.rental.contract.api;

import java.time.LocalDate;
import java.util.List;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Create-contract payload (approved Phase 3 decisions). Money travels as a
 * string (spec section 10, no JS floats). Exactly one lead tenant and at least
 * one tenant are enforced by the service (INVALID_CONTRACT_TENANT); duplicate
 * tenants by the service (DUPLICATE_CONTRACT_TENANT).
 */
public record CreateContractRequest(
        @NotNull Long roomId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String rentAmount,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String agreedDeposit,
        @NotNull @Min(1) @Max(31) Integer paymentDay,
        List<TenantEntry> tenants) {

    /** One contract party. Exactly one entry across the list must be the lead. */
    public record TenantEntry(@NotNull Long tenantId, @NotNull Boolean lead) {
    }
}
