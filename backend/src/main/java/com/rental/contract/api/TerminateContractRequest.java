package com.rental.contract.api;

import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Terminate-contract payload. terminationDate must fall within the contract
 * period; reason is required (DB CHECK ck_contract_termination also enforces
 * both fields for TERMINATED contracts).
 */
public record TerminateContractRequest(
        @NotNull LocalDate terminationDate,
        @NotBlank @Size(max = 500) String reason) {
}
