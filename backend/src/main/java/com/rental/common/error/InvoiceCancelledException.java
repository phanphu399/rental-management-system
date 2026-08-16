package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceCancelledException extends ApiException {

    public InvoiceCancelledException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVOICE_CANCELLED", "Invoice is cancelled");
    }
}