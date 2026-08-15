package com.rental.contract.api;

import java.time.LocalDate;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Update-contract payload (approved Phase 3 decisions). roomId and startDate
 * are immutable; endDate must be today or later. The tenant set is not editable
 * in this version.
 */
public record UpdateContractRequest(
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String rentAmount,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$",
                message = "must be a valid non-negative amount") String agreedDeposit,
        @NotNull @Min(1) @Max(31) Integer paymentDay,
        @NotNull LocalDate endDate) {
}
