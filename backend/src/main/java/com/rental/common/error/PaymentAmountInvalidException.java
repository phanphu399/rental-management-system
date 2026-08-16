package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentAmountInvalidException extends ApiException {

    public PaymentAmountInvalidException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "PAYMENT_AMOUNT_INVALID", detail);
    }
}