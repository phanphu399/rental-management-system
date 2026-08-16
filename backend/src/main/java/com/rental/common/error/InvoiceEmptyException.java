package com.rental.common.error;

import org.springframework.http.HttpStatus;

public class InvoiceEmptyException extends ApiException {

    public InvoiceEmptyException() {
        super(HttpStatus.CONFLICT, "INVOICE_EMPTY", "Invoice must contain at least one line item");
    }
}
