package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentAllocationInvalidException extends ApiException {

    public PaymentAllocationInvalidException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "PAYMENT_ALLOCATION_INVALID", detail);
    }
}