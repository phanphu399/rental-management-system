package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class IdempotencyKeyInvalidException extends ApiException {

    public IdempotencyKeyInvalidException() {
        super(HttpStatus.BAD_REQUEST, "IDEMPOTENCY_KEY_INVALID",
                "Idempotency-Key must be a valid UUID");
    }
}