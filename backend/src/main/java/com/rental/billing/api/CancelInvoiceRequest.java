package com.rental.billing.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cancellation requires a reason (decision 14). ISSUED -> CANCELLED is allowed
 * in Phase 5 (no payments); Phase 6 will block when payment allocations exist.
 */
public record CancelInvoiceRequest(@NotBlank @Size(max = 500) String reason) {
}
