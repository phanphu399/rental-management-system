package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class PaymentReversalReasonRequiredException extends ApiException {

    public PaymentReversalReasonRequiredException() {
        super(HttpStatus.BAD_REQUEST, "PAYMENT_REVERSAL_REASON_REQUIRED",
                "A reason is required to reverse a payment");
    }
}