package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentDateInvalidException extends ApiException {

    public PaymentDateInvalidException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "PAYMENT_DATE_INVALID",
                "Payment date must not be in the future");
    }
}