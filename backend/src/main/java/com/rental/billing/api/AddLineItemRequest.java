package com.rental.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.rental.billing.domain.InvoiceLineType;

/**
 * Add a manual line item to a DRAFT invoice (decision 11). Only INTERNET and
 * OTHER may be created manually; auto-generated lines (RENT/ELECTRICITY/WATER)
 * and LATE_FEE are rejected. amount is whole VND (string); totals are
 * recomputed from line items after every change.
 */
public record AddLineItemRequest(
        @NotNull InvoiceLineType type,
        @NotBlank @Size(max = 255) String description,
        @NotBlank @Pattern(regexp = "^\\d{1,12}(\\.\\d{1,2})?$") String amount) {
}
