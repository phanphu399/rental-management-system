package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentAlreadyReversedException extends ApiException {

    public PaymentAlreadyReversedException() {
        super(HttpStatus.CONFLICT, "PAYMENT_ALREADY_REVERSED", "Payment is already reversed");
    }
}