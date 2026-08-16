package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class BillingDataIncompleteException extends ApiException {

    public BillingDataIncompleteException(String message) {
        super(HttpStatus.CONFLICT, "BILLING_DATA_INCOMPLETE", message);
    }
}
