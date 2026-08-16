package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentExceedsOutstandingException extends ApiException {

    public PaymentExceedsOutstandingException() {
        super(HttpStatus.CONFLICT, "PAYMENT_EXCEEDS_OUTSTANDING",
                "Payment amount exceeds the total outstanding balance");
    }
}