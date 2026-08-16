package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceAlreadyIssuedException extends ApiException {

    public InvoiceAlreadyIssuedException() {
        super(HttpStatus.CONFLICT, "INVOICE_ALREADY_ISSUED", "Invoice is already issued");
    }
}
