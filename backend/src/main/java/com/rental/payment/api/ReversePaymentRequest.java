package com.rental.payment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reversal requires a reason (approved Phase 6 decisions). */
public record ReversePaymentRequest(@NotBlank @Size(max = 500) String reason) {
}