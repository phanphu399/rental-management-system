package com.rental.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Update a manual DRAFT line item (description/amount only; type is fixed at
 * creation). Amounts are whole VND strings.
 */
public record UpdateLineItemRequest(
        @NotBlank @Size(max = 255) String description,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$") String amount) {
}
