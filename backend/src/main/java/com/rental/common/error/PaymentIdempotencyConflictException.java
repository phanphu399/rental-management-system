package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentIdempotencyConflictException extends ApiException {

    public PaymentIdempotencyConflictException() {
        super(HttpStatus.CONFLICT, "PAYMENT_IDEMPOTENCY_CONFLICT",
                "Idempotency-Key was already used with a different payment payload");
    }
}